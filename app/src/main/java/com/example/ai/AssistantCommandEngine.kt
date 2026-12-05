package com.example.ai

import com.example.core.MoneyMath
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.LiabilityStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentSchedule
import com.example.data.model.ProjectRecord
import com.example.data.model.RiskLevel
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.repository.LiveFinancialSnapshot
import com.example.domain.FinancialEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface PendingAssistantAction {
    val actionId: String
    val summaryTitle: String
    val summaryLines: List<String>

    data class CreateTransaction(
        override val actionId: String = UUID.randomUUID().toString(),
        val txType: TransactionType,
        val scope: TxScope,
        val amountMinor: Long,
        val currency: String,
        val category: String,
        val description: String,
        val paymentMethod: PaymentMethod,
        val account: FinancialAccount,
        val project: ProjectRecord? = null
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تأكيد تسجيل ${txType.arabicLabel}"
        override val summaryLines: List<String>
            get() = buildList {
                add("النوع: ${txType.arabicLabel}")
                add("النطاق: ${scope.arabicLabel}")
                add("المبلغ: ${MoneyMath.formatMoney(amountMinor, currency)}")
                add("الحساب المستهدف: ${account.name} (الرصيد الحالي: ${MoneyMath.formatMoney(account.currentBalanceMinor, account.currency)})")
                add("التصنيف: $category")
                add("الوصف: $description")
                if (project != null) add("المشروع: ${project.name}")
            }
    }

    data class EditTransaction(
        override val actionId: String = UUID.randomUUID().toString(),
        val original: TransactionRecord,
        val updated: TransactionRecord
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تأكيد تعديل المعاملة ${original.txNumber}"
        override val summaryLines: List<String>
            get() = listOf(
                "رقم المعاملة: ${original.txNumber}",
                "المبلغ قبل التعديل: ${MoneyMath.formatMoney(original.amountMinor, original.currency)}",
                "المبلغ بعد التعديل: ${MoneyMath.formatMoney(updated.amountMinor, updated.currency)}",
                "الوصف قبل التعديل: ${original.description}",
                "الوصف بعد التعديل: ${updated.description}",
                "الحساب: ${updated.accountName} (سيتم ضبط الرصيد تلقائياً عند التأكيد)"
            )
    }

    data class DeleteTransaction(
        override val actionId: String = UUID.randomUUID().toString(),
        val target: TransactionRecord
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تأكيد حذف المعاملة ${target.txNumber}"
        override val summaryLines: List<String>
            get() = listOf(
                "رقم المعاملة: ${target.txNumber}",
                "النوع: ${TransactionType.safeValueOf(target.txType).arabicLabel}",
                "المبلغ: ${MoneyMath.formatMoney(target.amountMinor, target.currency)}",
                "الحساب: ${target.accountName}",
                "الوصف: ${target.description}",
                "تنبيه محاسبي: سيتم حذف القيد وعكس أثره على رصيد الحساب فور التأكيد."
            )
    }

    data class CreateLiability(
        override val actionId: String = UUID.randomUUID().toString(),
        val title: String,
        val creditorName: String,
        val category: LiabilityCategory,
        val scope: FinancialScope,
        val originalAmountMinor: Long,
        val currency: String = "EGP",
        val dueDateMillis: Long = System.currentTimeMillis() + 7L * 86_400_000L,
        val paymentSchedule: PaymentSchedule = PaymentSchedule.ONE_TIME,
        val riskLevel: RiskLevel = RiskLevel.MEDIUM,
        val notes: String? = null,
        val scopeExplicit: Boolean = false,
        val needsMissingDetails: Boolean = false
    ) : PendingAssistantAction {
        val isReadyToPersist: Boolean
            get() = originalAmountMinor > 0L && title.isNotBlank() && creditorName.isNotBlank() && !needsMissingDetails

        override val summaryTitle: String
            get() = if (needsMissingDetails) {
                "استكمال بيانات الالتزام المالي"
            } else {
                "تأكيد تسجيل التزام مالي (${category.arabicLabel})"
            }

        override val summaryLines: List<String>
            get() = listOf(
                "نوع العملية: تسجيل التزام مالي جديد (${category.arabicLabel})",
                "القيمة: ${MoneyMath.formatMoney(originalAmountMinor, currency)}",
                "النطاق: ${scope.arabicLabel}" + if (scopeExplicit) "" else " (افتراضي — يمكن تغييره)",
                "البيان: ${title.ifBlank { "مطلوب تحديده" }}",
                "الدائن / المستفيد: ${creditorName.ifBlank { "مطلوب تحديده" }}",
                "تاريخ الاستحقاق: ${MoneyMath.formatDate(dueDateMillis)}",
                "الأثر المحاسبي: يُضاف لالتزامات ${if (scope == FinancialScope.PERSONAL) "المالك الشخصية" else "الشركة"} دون المساس بأرصدة النقدية حتى السداد."
            )
    }

    data class PayLiability(
        override val actionId: String = UUID.randomUUID().toString(),
        val liability: LiabilityRecord,
        val account: FinancialAccount,
        val paymentMinor: Long,
        val paymentMethod: PaymentMethod = PaymentMethod.CASH
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تأكيد سداد التزام (${liability.title})"

        override val summaryLines: List<String>
            get() = listOf(
                "الالتزام: ${liability.title} (${liability.creditorName})",
                "المتبقي قبل السداد: ${MoneyMath.formatMoney(liability.remainingAmountMinor, liability.currency)}",
                "مبلغ السداد: ${MoneyMath.formatMoney(paymentMinor, account.currency)}",
                "المتبقي بعد السداد: ${MoneyMath.formatMoney((liability.remainingAmountMinor - paymentMinor).coerceAtLeast(0L), liability.currency)}",
                "الدفع من: ${account.name} (الرصيد: ${MoneyMath.formatMoney(account.currentBalanceMinor, account.currency)})"
            )
    }

    data class CreateReceivable(
        override val actionId: String = UUID.randomUUID().toString(),
        val partyName: String,
        val amountMinor: Long,
        val currency: String = "EGP",
        val scope: FinancialScope = FinancialScope.COMPANY,
        val description: String
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تأكيد تسجيل حساب لينا (${partyName.ifBlank { "عميل" }})"
        override val summaryLines: List<String>
            get() = listOf(
                "النوع: فلوس لينا عند الغير (مستحقات)",
                "الشخص / الجهة: ${partyName.ifBlank { "مطلوب تحديد الاسم" }}",
                "المبلغ: ${MoneyMath.formatMoney(amountMinor, currency)}",
                "الوصف: $description"
            )
    }

    data class ChooseTransactionKind(
        override val actionId: String = UUID.randomUUID().toString(),
        val amountMinor: Long,
        val currency: String = "EGP",
        val description: String,
        val rawPrompt: String,
        val account: FinancialAccount,
        val selectedChoice: String = "EXPENSE", // INCOME, EXPENSE, ON_ME, FOR_ME
        val partyName: String = ""
    ) : PendingAssistantAction {
        override val summaryTitle: String
            get() = "تحديد نوع المبلغ (${MoneyMath.formatMoney(amountMinor, currency)})"
        override val summaryLines: List<String>
            get() = listOf(
                "المبلغ المسموع: ${MoneyMath.formatMoney(amountMinor, currency)}",
                "الحساب: ${account.name}",
                "اختر التصنيف بضغطة واحدة أدناه (اللي داخل / اللي خارج / علينا / لينا)"
            )
    }
}

sealed interface AssistantExecutionOutcome {
    data class Reply(
        val text: String,
        val pendingAction: PendingAssistantAction? = null,
        val actionSucceeded: Boolean = false
    ) : AssistantExecutionOutcome

    data class NeedsGeminiStream(
        val question: String,
        val context: String,
        val history: List<AiConversationTurn> = emptyList()
    ) : AssistantExecutionOutcome

    data class Unauthorized(val message: String) : AssistantExecutionOutcome
    data class Error(val message: String) : AssistantExecutionOutcome
}

enum class ParsedIntentKind {
    CONFIRM_PENDING,
    CANCEL_PENDING,
    COMPLETE_PENDING_LIABILITY,
    QUERY_TREASURY_BALANCE,
    QUERY_INCOME_EXPENSE_TOTALS,
    QUERY_RECENT_TRANSACTIONS,
    QUERY_CONTACTS,
    QUERY_LIABILITIES,
    GENERATE_PERIOD_REPORT,
    PREPARE_CREATE_TX,
    PREPARE_CREATE_LIABILITY,
    PREPARE_CREATE_RECEIVABLE,
    PREPARE_CHOOSE_TX_KIND,
    PREPARE_PAY_LIABILITY,
    PREPARE_EDIT_TX,
    PREPARE_DELETE_TX,
    ANALYTICAL_OR_OPEN,
    UNKNOWN_NEEDS_CLARIFICATION
}

data class ParsedAssistantCommand(
    val kind: ParsedIntentKind,
    val rawText: String,
    val normalizedText: String,
    val txType: TransactionType? = null,
    val scope: TxScope? = null,
    val liabilityScope: FinancialScope? = null,
    val liabilityScopeExplicit: Boolean = false,
    val liabilityCategory: LiabilityCategory = LiabilityCategory.COMPANY_DEBT,
    val creditorName: String = "",
    val liabilityTitle: String = "",
    val currency: String = "EGP",
    val amountMinor: Long? = null,
    val recentLimit: Int = 5,
    val targetTxNumber: String? = null,
    val useLatestTx: Boolean = false,
    val newDescription: String? = null,
    val contactFilter: ContactType? = null,
    val reportStartMillis: Long? = null,
    val reportEndMillis: Long? = null,
    val reportPeriodLabel: String = "كامل الفترة المسجلة",
    val accountHint: String? = null,
    val projectHint: String? = null,
    val description: String = "",
    val category: String = "",
    val partyName: String = "",
    val clarificationReason: String? = null
)

class AssistantCommandEngine(
    private val repository: FinancialRepository,
    private val aiService: AiFinancialAssistantService = AiFinancialAssistantService()
) {
    private val executedActionIds = Collections.synchronizedSet(mutableSetOf<String>())
    suspend fun processPrompt(
        prompt: String,
        pendingAction: PendingAssistantAction?,
        isOnline: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        conversationHistory: List<AiConversationTurn> = emptyList()
    ): AssistantExecutionOutcome {
        val authorizedUid = repository.authorizedUserIdOrNull()
            ?: return AssistantExecutionOutcome.Unauthorized(
                "غير مصرح: يرجى تسجيل الدخول بحساب المالك المعتمد قبل تنفيذ أي استعلام أو عملية مالية."
            )

        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return AssistantExecutionOutcome.Reply("يرجى كتابة أو نطق الأمر المالي المطلوب تنفيذه.")
        }

        val parsed = parseCommand(trimmed, pendingAction = pendingAction, nowMillis = nowMillis)

        return when (parsed.kind) {
            ParsedIntentKind.CONFIRM_PENDING -> {
                if (pendingAction == null) {
                    AssistantExecutionOutcome.Reply("لا توجد عملية معلّقة حالياً بانتظار التأكيد.")
                } else {
                    confirmPendingAction(pendingAction, authorizedUid)
                }
            }

            ParsedIntentKind.CANCEL_PENDING -> {
                if (pendingAction == null) {
                    AssistantExecutionOutcome.Reply("لا توجد عملية معلّقة لإلغائها.")
                } else {
                    AssistantExecutionOutcome.Reply("تم إلغاء العملية المعلّقة (${pendingAction.summaryTitle}) ولم يتم تعديل قاعدة البيانات.")
                }
            }

            ParsedIntentKind.COMPLETE_PENDING_LIABILITY -> {
                val draft = pendingAction as? PendingAssistantAction.CreateLiability
                if (draft == null) {
                    AssistantExecutionOutcome.Reply("لا يوجد مسودة التزام مالي معلّقة حالياً.")
                } else {
                    completePendingLiability(draft, trimmed)
                }
            }

            ParsedIntentKind.QUERY_TREASURY_BALANCE -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(formatTreasuryBalances(snapshot))
            }

            ParsedIntentKind.QUERY_INCOME_EXPENSE_TOTALS -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(formatIncomeExpenseTotals(snapshot))
            }

            ParsedIntentKind.QUERY_RECENT_TRANSACTIONS -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(formatRecentTransactions(snapshot, parsed.recentLimit))
            }

            ParsedIntentKind.QUERY_CONTACTS -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(formatContactsReport(snapshot, parsed.contactFilter))
            }

            ParsedIntentKind.QUERY_LIABILITIES -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(formatLiabilitiesReport(snapshot, parsed.liabilityScope))
            }

            ParsedIntentKind.GENERATE_PERIOD_REPORT -> {
                val snapshot = repository.loadLiveSnapshot()
                AssistantExecutionOutcome.Reply(
                    formatPeriodReport(
                        snapshot = snapshot,
                        startMillis = parsed.reportStartMillis,
                        endMillis = parsed.reportEndMillis,
                        periodLabel = parsed.reportPeriodLabel
                    )
                )
            }

            ParsedIntentKind.PREPARE_CREATE_TX -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareCreateTransaction(parsed, snapshot)
            }

            ParsedIntentKind.PREPARE_CREATE_LIABILITY -> {
                prepareCreateLiability(parsed)
            }

            ParsedIntentKind.PREPARE_CREATE_RECEIVABLE -> {
                prepareCreateReceivable(parsed)
            }

            ParsedIntentKind.PREPARE_CHOOSE_TX_KIND -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareChooseTransactionKind(parsed, snapshot)
            }

            ParsedIntentKind.PREPARE_PAY_LIABILITY -> {
                val snapshot = repository.loadLiveSnapshot()
                preparePayLiability(parsed, snapshot)
            }

            ParsedIntentKind.PREPARE_EDIT_TX -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareEditTransaction(parsed, snapshot)
            }

            ParsedIntentKind.PREPARE_DELETE_TX -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareDeleteTransaction(parsed, snapshot)
            }

            ParsedIntentKind.UNKNOWN_NEEDS_CLARIFICATION -> {
                when {
                    parsed.clarificationReason != null -> {
                        AssistantExecutionOutcome.Reply(parsed.clarificationReason)
                    }
                    !isOnline -> {
                        AssistantExecutionOutcome.Reply(
                            "لم أفهم المطلوب بدقة. يمكنك أن تطلب مثلاً:\n• اعرض رصيد الخزينة\n• اعرض الالتزامات القائمة\n• سجل لي التزام مالي بقيمة 2000 جنيه\n• سجّل مصروف 500 جنيه نقل بضاعة\n• استخرج تقريراً مالياً لهذا الشهر"
                        )
                    }
                    else -> {
                        handleInteractiveGeminiTurn(trimmed, conversationHistory)
                    }
                }
            }

            ParsedIntentKind.ANALYTICAL_OR_OPEN -> {
                if (!isOnline) {
                    AssistantExecutionOutcome.Reply(
                        "التحليل الحواري الذكي يتطلب اتصالاً بالإنترنت.\nيمكنك استخدام الأوامر المباشرة دون إنترنت مثل: «اعرض رصيد الخزينة»، «اعرض الالتزامات»، «سجل لي التزام مالي بقيمة 2000 جنيه»، «سجّل مصروف 100 جنيه...»، و«استخرج تقريراً مالياً لهذا الشهر»."
                    )
                } else {
                    handleInteractiveGeminiTurn(trimmed, conversationHistory)
                }
            }
        }
    }

    private suspend fun handleInteractiveGeminiTurn(
        prompt: String,
        conversationHistory: List<AiConversationTurn>
    ): AssistantExecutionOutcome {
        val snapshot = repository.loadLiveSnapshot()
        val context = aiService.buildLiveFinancialContext(snapshot)
        val aiIntent = aiService.analyzeConversationalCommand(
            userPrompt = prompt,
            history = conversationHistory,
            financialContext = context
        )
        return when (aiIntent.intentType) {
            AiInteractiveIntentType.CREATE_TRANSACTION -> {
                val amountMinor = aiIntent.amountMinor
                if (amountMinor == null || amountMinor <= 0L) {
                    AssistantExecutionOutcome.Reply(
                        aiIntent.assistantMessage.ifBlank {
                            "لتسجيل المعاملة بدقة، يرجى تحديد المبلغ بالأرقام ونوع العملية (مثال: 500 جنيه مصروف نقل)."
                        }
                    )
                } else {
                    val txType = TransactionType.safeValueOf(aiIntent.txType)
                    val scope = if (aiIntent.scope.equals("PERSONAL", ignoreCase = true)) TxScope.PERSONAL else TxScope.COMPANY
                    val aiParsed = ParsedAssistantCommand(
                        kind = ParsedIntentKind.PREPARE_CREATE_TX,
                        rawText = prompt,
                        normalizedText = normalizeArabic(prompt),
                        txType = txType,
                        scope = scope,
                        currency = aiIntent.currency.ifBlank { "EGP" },
                        amountMinor = amountMinor,
                        accountHint = aiIntent.accountHint,
                        projectHint = aiIntent.projectHint,
                        description = aiIntent.description.ifBlank { prompt },
                        category = aiIntent.category.ifBlank { inferCategory(normalizeArabic(prompt), txType) }
                    )
                    prepareCreateTransaction(aiParsed, snapshot)
                }
            }

            AiInteractiveIntentType.CREATE_LIABILITY -> {
                val amountMinor = aiIntent.amountMinor
                if (amountMinor == null || amountMinor <= 0L) {
                    AssistantExecutionOutcome.Reply(
                        aiIntent.assistantMessage.ifBlank {
                            "لتسجيل الالتزام المالي، يرجى تحديد المبلغ بالأرقام واسم الدائن أو المستفيد."
                        }
                    )
                } else {
                    val liabScope = if (aiIntent.scope.equals("PERSONAL", ignoreCase = true)) {
                        FinancialScope.PERSONAL
                    } else {
                        FinancialScope.COMPANY
                    }
                    val aiParsed = ParsedAssistantCommand(
                        kind = ParsedIntentKind.PREPARE_CREATE_LIABILITY,
                        rawText = prompt,
                        normalizedText = normalizeArabic(prompt),
                        amountMinor = amountMinor,
                        currency = aiIntent.currency.ifBlank { "EGP" },
                        liabilityScope = liabScope,
                        liabilityScopeExplicit = aiIntent.scope.isNotBlank(),
                        liabilityCategory = LiabilityCategory.safeValueOf(aiIntent.liabilityCategory),
                        creditorName = aiIntent.creditorName,
                        liabilityTitle = aiIntent.description
                    )
                    prepareCreateLiability(aiParsed)
                }
            }

            AiInteractiveIntentType.PAY_LIABILITY -> {
                val aiParsed = ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_PAY_LIABILITY,
                    rawText = prompt,
                    normalizedText = normalizeArabic(prompt),
                    amountMinor = aiIntent.amountMinor,
                    creditorName = aiIntent.creditorName,
                    accountHint = aiIntent.accountHint
                )
                preparePayLiability(aiParsed, snapshot)
            }

            AiInteractiveIntentType.EDIT_TRANSACTION -> {
                val aiParsed = ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_EDIT_TX,
                    rawText = prompt,
                    normalizedText = normalizeArabic(prompt),
                    amountMinor = aiIntent.amountMinor,
                    targetTxNumber = aiIntent.targetTxNumber,
                    useLatestTx = aiIntent.useLatestTx || aiIntent.targetTxNumber == null,
                    newDescription = aiIntent.description.takeIf { it.isNotBlank() }
                )
                prepareEditTransaction(aiParsed, snapshot)
            }

            AiInteractiveIntentType.DELETE_TRANSACTION -> {
                val aiParsed = ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_DELETE_TX,
                    rawText = prompt,
                    normalizedText = normalizeArabic(prompt),
                    targetTxNumber = aiIntent.targetTxNumber,
                    useLatestTx = aiIntent.useLatestTx || aiIntent.targetTxNumber == null
                )
                prepareDeleteTransaction(aiParsed, snapshot)
            }

            AiInteractiveIntentType.CHAT_OR_ANALYSIS -> {
                AssistantExecutionOutcome.NeedsGeminiStream(
                    question = prompt,
                    context = context,
                    history = conversationHistory
                )
            }
        }
    }

    suspend fun confirmPendingAction(
        pending: PendingAssistantAction,
        expectedUid: String? = null
    ): AssistantExecutionOutcome {
        val authorizedUid = repository.authorizedUserIdOrNull()
        if (authorizedUid == null || (expectedUid != null && authorizedUid != expectedUid)) {
            return AssistantExecutionOutcome.Unauthorized(
                "غير مصرح: انتهت صلاحية جلسة المالك أو أن الحساب غير مخول لتنفيذ التعديل."
            )
        }

        if (executedActionIds.contains(pending.actionId)) {
            return AssistantExecutionOutcome.Reply(
                text = "تم تنفيذ هذه العملية مسبقاً بالفعل — تم منع التكرار لحماية الدقة المحاسبية.",
                actionSucceeded = false
            )
        }

        return when (pending) {
            is PendingAssistantAction.CreateTransaction -> {
                val currentSnapshot = repository.loadLiveSnapshot()
                val tx = TransactionRecord(
                    txDateMillis = System.currentTimeMillis(),
                    scope = pending.scope.name,
                    txType = pending.txType.name,
                    category = pending.category,
                    accountId = pending.account.id,
                    accountName = pending.account.name,
                    projectId = pending.project?.id,
                    projectName = pending.project?.name,
                    amountMinor = pending.amountMinor,
                    currency = pending.account.currency,
                    exchangeRateScaled = MoneyMath.QTY_SCALE,
                    egpEquivalentMinor = pending.amountMinor,
                    paymentMethod = pending.paymentMethod.name,
                    description = pending.description,
                    status = TransactionStatus.POSTED.name,
                    notes = "أُنشئت ونُفّذت عبر المساعد المالي الذكي بعد تأكيد المالك"
                )
                val saveRes = repository.recordTransaction(tx, currentSnapshot.transactions)
                saveRes.fold(
                    onSuccess = { savedId ->
                        val verifiedSnapshot = repository.loadLiveSnapshot()
                        val savedTx = verifiedSnapshot.transactions.firstOrNull { it.id == savedId }
                        val updatedAcc = verifiedSnapshot.accounts.firstOrNull { it.id == pending.account.id }
                        if (savedTx == null) {
                            AssistantExecutionOutcome.Error("تعذر التحقق من حفظ المعاملة في قاعدة البيانات المحلية.")
                        } else {
                            executedActionIds.add(pending.actionId)
                            val balanceLine = updatedAcc?.let {
                                "الرصيد المحدّث لحساب (${it.name}): ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}"
                            } ?: "تم تحديث أرصدة الحسابات في قاعدة البيانات."
                            AssistantExecutionOutcome.Reply(
                                text = buildString {
                                    appendLine("تم تنفيذ وحفظ المعاملة فعلياً في قاعدة البيانات:")
                                    appendLine("• رقم العملية: ${savedTx.txNumber}")
                                    appendLine("• النوع: ${TransactionType.safeValueOf(savedTx.txType).arabicLabel}")
                                    appendLine("• المبلغ: ${MoneyMath.formatMoney(savedTx.amountMinor, savedTx.currency)}")
                                    appendLine("• الوصف: ${savedTx.description}")
                                    appendLine("• $balanceLine")
                                }.trim(),
                                actionSucceeded = true
                            )
                        }
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "فشل حفظ المعاملة في قاعدة البيانات.")
                    }
                )
            }

            is PendingAssistantAction.CreateLiability -> {
                if (pending.needsMissingDetails || pending.title.isBlank() || pending.creditorName.isBlank()) {
                    return AssistantExecutionOutcome.Reply(
                        text = buildString {
                            appendLine("لا يمكن الحفظ قبل استكمال البيانات الضرورية للالتزام:")
                            appendLine("• القيمة المستخرجة: ${MoneyMath.formatMoney(pending.originalAmountMinor, pending.currency)}")
                            appendLine("• يرجى تحديد: اسم الدائن/المستفيد، بيان الالتزام، والنطاق (الشركة أم شخصي).")
                        }.trim(),
                        pendingAction = pending
                    )
                }

                val record = LiabilityRecord(
                    title = pending.title.trim(),
                    creditorName = pending.creditorName.trim(),
                    category = pending.category.name,
                    scope = pending.scope.name,
                    originalAmountMinor = pending.originalAmountMinor,
                    paidAmountMinor = 0L,
                    remainingAmountMinor = pending.originalAmountMinor,
                    currency = pending.currency,
                    dueDateMillis = pending.dueDateMillis,
                    paymentSchedule = pending.paymentSchedule.name,
                    riskLevel = pending.riskLevel.name,
                    negotiable = true,
                    status = LiabilityStatus.ACTIVE.name,
                    notes = pending.notes?.takeIf { it.isNotBlank() } ?: "أُنشئ ونُفّذ عبر المساعد المالي الذكي بعد تأكيد المالك"
                )
                val saveRes = repository.saveLiability(record)
                saveRes.fold(
                    onSuccess = { savedId ->
                        val verifiedSnapshot = repository.loadLiveSnapshot()
                        val savedLiability = verifiedSnapshot.liabilities.firstOrNull { it.id == savedId }
                        if (savedLiability == null) {
                            AssistantExecutionOutcome.Error("تعذر التحقق من حفظ الالتزام في قاعدة البيانات المحلية.")
                        } else {
                            executedActionIds.add(pending.actionId)
                            val scopeTotal = if (savedLiability.scope == FinancialScope.PERSONAL.name) {
                                verifiedSnapshot.overview.personal.totalLiabilitiesMinor
                            } else {
                                verifiedSnapshot.overview.company.totalLiabilitiesMinor
                            }
                            AssistantExecutionOutcome.Reply(
                                text = buildString {
                                    appendLine("تم تسجيل وحفظ الالتزام المالي فعلياً في قاعدة البيانات:")
                                    appendLine("• البيان: ${savedLiability.title}")
                                    appendLine("• الدائن: ${savedLiability.creditorName}")
                                    appendLine("• النطاق: ${FinancialScope.safeValueOf(savedLiability.scope).arabicLabel}")
                                    appendLine("• القيمة: ${MoneyMath.formatMoney(savedLiability.originalAmountMinor, savedLiability.currency)}")
                                    appendLine("• إجمالي التزامات هذا النطاق الآن: ${MoneyMath.formatMoney(scopeTotal, savedLiability.currency)}")
                                    appendLine("• الحالة: ${LiabilityStatus.safeValueOf(savedLiability.status).arabicLabel} (سيظهر فوراً في صفحة الالتزامات دون تغيير السيولة النقدية)")
                                }.trim(),
                                actionSucceeded = true
                            )
                        }
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "فشل حفظ الالتزام المالي في قاعدة البيانات.")
                    }
                )
            }

            is PendingAssistantAction.PayLiability -> {
                val payRes = repository.recordLiabilityPayment(
                    liability = pending.liability,
                    account = pending.account,
                    paymentMinor = pending.paymentMinor,
                    paymentMethod = pending.paymentMethod.name,
                    notes = "سداد التزام عبر المساعد المالي الذكي بعد تأكيد المالك"
                )
                payRes.fold(
                    onSuccess = {
                        executedActionIds.add(pending.actionId)
                        val verified = repository.loadLiveSnapshot()
                        val updatedLiab = verified.liabilities.firstOrNull { it.id == pending.liability.id }
                        val updatedAcc = verified.accounts.firstOrNull { it.id == pending.account.id }
                        AssistantExecutionOutcome.Reply(
                            text = buildString {
                                appendLine("تم تنفيذ سداد الالتزام وتحديث الأرصدة فعلياً:")
                                appendLine("• الالتزام: ${pending.liability.title}")
                                appendLine("• المبلغ المسدد: ${MoneyMath.formatMoney(pending.paymentMinor, pending.account.currency)}")
                                updatedLiab?.let {
                                    appendLine("• المتبقي على الالتزام: ${MoneyMath.formatMoney(it.remainingAmountMinor, it.currency)} (${LiabilityStatus.safeValueOf(it.status).arabicLabel})")
                                }
                                updatedAcc?.let {
                                    appendLine("• الرصيد المحدّث لحساب (${it.name}): ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
                                }
                            }.trim(),
                            actionSucceeded = true
                        )
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "فشل تسجيل سداد الالتزام في قاعدة البيانات.")
                    }
                )
            }

            is PendingAssistantAction.EditTransaction -> {
                val updateRes = repository.updateTransactionSafely(pending.updated)
                updateRes.fold(
                    onSuccess = { persisted ->
                        executedActionIds.add(pending.actionId)
                        val verifiedSnapshot = repository.loadLiveSnapshot()
                        val updatedAcc = verifiedSnapshot.accounts.firstOrNull { it.id == persisted.accountId }
                        AssistantExecutionOutcome.Reply(
                            text = buildString {
                                appendLine("تم تعديل المعاملة فعلياً في قاعدة البيانات:")
                                appendLine("• رقم العملية: ${persisted.txNumber}")
                                appendLine("• المبلغ المحدّث: ${MoneyMath.formatMoney(persisted.amountMinor, persisted.currency)}")
                                appendLine("• الوصف المحدّث: ${persisted.description}")
                                updatedAcc?.let {
                                    appendLine("• الرصيد المحدّث لحساب (${it.name}): ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
                                }
                            }.trim(),
                            actionSucceeded = true
                        )
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "فشل تعديل المعاملة في قاعدة البيانات.")
                    }
                )
            }

            is PendingAssistantAction.DeleteTransaction -> {
                val deleteRes = repository.deleteTransactionAndReverseBalance(pending.target)
                deleteRes.fold(
                    onSuccess = {
                        executedActionIds.add(pending.actionId)
                        val verifiedSnapshot = repository.loadLiveSnapshot()
                        val updatedAcc = verifiedSnapshot.accounts.firstOrNull { it.id == pending.target.accountId }
                        AssistantExecutionOutcome.Reply(
                            text = buildString {
                                appendLine("تم حذف المعاملة ${pending.target.txNumber} وعكس أثرها على الأرصدة فعلياً:")
                                appendLine("• المبلغ المعكوس: ${MoneyMath.formatMoney(pending.target.amountMinor, pending.target.currency)}")
                                updatedAcc?.let {
                                    appendLine("• الرصيد المحدّث لحساب (${it.name}): ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
                                }
                            }.trim(),
                            actionSucceeded = true
                        )
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "فشل حذف المعاملة في قاعدة البيانات.")
                    }
                )
            }

            is PendingAssistantAction.CreateReceivable -> {
                val cleanParty = pending.partyName.trim()
                if (cleanParty.isBlank()) {
                    return AssistantExecutionOutcome.Reply(
                        text = "يرجى كتابة اسم الشخص أو الجهة التي لنا عندها هذا المبلغ.",
                        pendingAction = pending
                    )
                }
                val res = repository.recordCustomerReceivable(
                    partyName = cleanParty,
                    amountMinor = pending.amountMinor,
                    description = pending.description,
                    scope = pending.scope
                )
                res.fold(
                    onSuccess = {
                        executedActionIds.add(pending.actionId)
                        AssistantExecutionOutcome.Reply(
                            text = buildString {
                                appendLine("تم تسجيل حساب لينا بنجاح:")
                                appendLine("• الشخص / الجهة: $cleanParty")
                                appendLine("• المبلغ المستحق لينا: ${MoneyMath.formatMoney(pending.amountMinor, pending.currency)}")
                                append("• سيظهر مباشرة في «حساب لينا» وملف الشخص.")
                            }.trim(),
                            actionSucceeded = true
                        )
                    },
                    onFailure = { err ->
                        AssistantExecutionOutcome.Error(err.localizedMessage ?: "تعذر حفظ الحساب المستحق لينا.")
                    }
                )
            }

            is PendingAssistantAction.ChooseTransactionKind -> {
                val choice = pending.selectedChoice.uppercase(Locale.ROOT)
                when (choice) {
                    "ON_ME" -> {
                        val creditor = pending.partyName.trim().ifBlank { "مستفيد" }
                        val liab = PendingAssistantAction.CreateLiability(
                            actionId = pending.actionId,
                            title = pending.description.ifBlank { "دين / مستحق لصالح $creditor" },
                            creditorName = creditor,
                            category = LiabilityCategory.COMPANY_DEBT,
                            scope = FinancialScope.COMPANY,
                            originalAmountMinor = pending.amountMinor,
                            currency = pending.currency,
                            scopeExplicit = true,
                            needsMissingDetails = false
                        )
                        confirmPendingAction(liab, expectedUid)
                    }
                    "FOR_ME" -> {
                        val party = pending.partyName.trim()
                        if (party.isBlank()) {
                            return AssistantExecutionOutcome.Reply(
                                text = "اكتب اسم الشخص المطلوب تسجيل المبلغ عليه في خانة الاسم ثم اضغط تأكيد.",
                                pendingAction = pending
                            )
                        }
                        val rec = PendingAssistantAction.CreateReceivable(
                            actionId = pending.actionId,
                            partyName = party,
                            amountMinor = pending.amountMinor,
                            currency = pending.currency,
                            scope = FinancialScope.COMPANY,
                            description = pending.description.ifBlank { "حساب لينا عند $party" }
                        )
                        confirmPendingAction(rec, expectedUid)
                    }
                    else -> {
                        val txType = if (choice == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE
                        val createTx = PendingAssistantAction.CreateTransaction(
                            actionId = pending.actionId,
                            txType = txType,
                            scope = if (pending.account.scope == FinancialScope.PERSONAL.name) TxScope.PERSONAL else TxScope.COMPANY,
                            amountMinor = pending.amountMinor,
                            currency = pending.account.currency,
                            category = if (txType == TransactionType.INCOME) "اللي داخل" else "اللي خارج",
                            description = pending.description.ifBlank { "${txType.arabicLabel} (${MoneyMath.formatMoney(pending.amountMinor)})" },
                            paymentMethod = PaymentMethod.CASH,
                            account = pending.account
                        )
                        confirmPendingAction(createTx, expectedUid)
                    }
                }
            }
        }
    }

    private fun prepareCreateLiability(parsed: ParsedAssistantCommand): AssistantExecutionOutcome {
        val amountMinor = parsed.amountMinor
        if (amountMinor == null || amountMinor <= 0L) {
            return AssistantExecutionOutcome.Reply(
                "لتسجيل التزام مالي جديد، يرجى تحديد المبلغ بالأرقام (مثال: «سجل لي التزام مالي بقيمة 2000 جنيه لمورد التوريدات - الشركة»)."
            )
        }

        val scope = parsed.liabilityScope
            ?: if (parsed.liabilityCategory == LiabilityCategory.PERSONAL_DEBT) FinancialScope.PERSONAL else FinancialScope.COMPANY
        val category = if (scope == FinancialScope.PERSONAL && parsed.liabilityCategory == LiabilityCategory.COMPANY_DEBT) {
            LiabilityCategory.PERSONAL_DEBT
        } else {
            parsed.liabilityCategory
        }

        val hasTitleAndCreditor = parsed.liabilityTitle.isNotBlank() && parsed.creditorName.isNotBlank()
        val needsMissing = !hasTitleAndCreditor

        val draft = PendingAssistantAction.CreateLiability(
            title = parsed.liabilityTitle,
            creditorName = parsed.creditorName,
            category = category,
            scope = scope,
            originalAmountMinor = amountMinor,
            currency = parsed.currency,
            scopeExplicit = parsed.liabilityScopeExplicit,
            needsMissingDetails = needsMissing
        )

        return if (needsMissing) {
            AssistantExecutionOutcome.Reply(
                text = buildString {
                    appendLine("تم تحليل الأمر المالي:")
                    appendLine("• نوع العملية: تسجيل التزام مالي (${category.arabicLabel})")
                    appendLine("• المبلغ والعملة: ${MoneyMath.formatMoney(amountMinor, parsed.currency)}")
                    appendLine()
                    appendLine("يرجى تزويدي بالبيانات الضرورية الناقصة فقط لإعداد ملخص التأكيد:")
                    appendLine("1. اسم الدائن / المستفيد وبيان الالتزام (مثال: مورد توريدات مدرسية)")
                    appendLine("2. النطاق: حسابات الشركة أم حساب شخصي؟")
                    append("(يمكنك إرسالها في رسالة واحدة مثل: «مورد توريدات - الشركة» أو استكمالها مباشرة في البطاقة أدناه)")
                }.trim(),
                pendingAction = draft
            )
        } else {
            AssistantExecutionOutcome.Reply(
                text = buildString {
                    appendLine("ملخص الالتزام المالي قبل الحفظ — يرجى التأكيد للاعتماد:")
                    draft.summaryLines.forEach { appendLine("• $it") }
                }.trim(),
                pendingAction = draft
            )
        }
    }

    private fun completePendingLiability(
        draft: PendingAssistantAction.CreateLiability,
        rawFollowUp: String
    ): AssistantExecutionOutcome {
        val normalizedNumbers = normalizeNumerals(rawFollowUp.trim())
        val norm = normalizeArabic(normalizedNumbers)

        val explicitScope = when {
            norm.contains("شخصي") || norm.contains("لنفسي") || norm.contains("خاص") -> FinancialScope.PERSONAL
            norm.contains("شرك") || norm.contains("عمل") || norm.contains("تجاري") -> FinancialScope.COMPANY
            else -> null
        }
        val finalScope = explicitScope ?: draft.scope
        val finalScopeExplicit = explicitScope != null || draft.scopeExplicit
        val finalCategory = if (finalScope == FinancialScope.PERSONAL && draft.category == LiabilityCategory.COMPANY_DEBT) {
            LiabilityCategory.PERSONAL_DEBT
        } else if (finalScope == FinancialScope.COMPANY && draft.category == LiabilityCategory.PERSONAL_DEBT) {
            LiabilityCategory.COMPANY_DEBT
        } else {
            inferLiabilityCategory(norm, finalScope)
        }

        val (extractedTitle, extractedCreditor) = extractLiabilityTitleAndCreditor(normalizedNumbers)
        val newTitle = extractedTitle.ifBlank { draft.title }
        val newCreditor = extractedCreditor.ifBlank { draft.creditorName }

        val updated = draft.copy(
            title = newTitle,
            creditorName = newCreditor,
            category = finalCategory,
            scope = finalScope,
            scopeExplicit = finalScopeExplicit,
            needsMissingDetails = newTitle.isBlank() || newCreditor.isBlank()
        )

        return if (updated.needsMissingDetails) {
            AssistantExecutionOutcome.Reply(
                text = buildString {
                    appendLine("تم تحديث النطاق إلى: ${finalScope.arabicLabel}.")
                    appendLine("ما زال مطلوباً تحديد اسم الدائن / المستفيد وبيان الالتزام لإتمام التسجيل بقيمة ${MoneyMath.formatMoney(updated.originalAmountMinor, updated.currency)}.")
                }.trim(),
                pendingAction = updated
            )
        } else {
            AssistantExecutionOutcome.Reply(
                text = buildString {
                    appendLine("ملخص الالتزام المالي جاهز — يرجى التأكيد قبل الحفظ الفعلي:")
                    updated.summaryLines.forEach { appendLine("• $it") }
                }.trim(),
                pendingAction = updated
            )
        }
    }

    private suspend fun preparePayLiability(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val openLiabilities = snapshot.liabilities.filter {
            it.status != LiabilityStatus.SETTLED.name && it.remainingAmountMinor > 0L
        }
        if (openLiabilities.isEmpty()) {
            // If user said "تصفية 500 لحساب فلان" with an amount and no open liabilities, treat as settlement expense
            if ((parsed.amountMinor ?: 0L) > 0L) {
                val fallbackTx = parsed.copy(
                    kind = ParsedIntentKind.PREPARE_CREATE_TX,
                    txType = TransactionType.SUPPLIER_PAYMENT,
                    category = "تصفية / تسوية",
                    description = parsed.rawText
                )
                return prepareCreateTransaction(fallbackTx, snapshot)
            }
            return AssistantExecutionOutcome.Reply("لا توجد التزامات قائمة غير مسددة في قاعدة البيانات حالياً.")
        }
        val activeAccounts = snapshot.accounts.filter { !it.archived }.ifEmpty {
            listOf(repository.ensureDefaultAccount(FinancialScope.COMPANY))
        }

        val targetLiab = openLiabilities.firstOrNull { liab ->
            parsed.creditorName.isNotBlank() && (
                liab.creditorName.contains(parsed.creditorName, ignoreCase = true) ||
                    liab.title.contains(parsed.creditorName, ignoreCase = true)
                )
        } ?: openLiabilities.first()

        val payAmount = (parsed.amountMinor ?: targetLiab.remainingAmountMinor)
            .coerceAtMost(targetLiab.remainingAmountMinor)
        if (payAmount <= 0L) {
            return AssistantExecutionOutcome.Reply("يرجى تحديد مبلغ سداد صحيح أكبر من الصفر.")
        }

        val account = activeAccounts.firstOrNull { acc ->
            acc.scope == targetLiab.scope && (
                parsed.accountHint == null || acc.name.contains(parsed.accountHint, ignoreCase = true)
                )
        } ?: activeAccounts.firstOrNull { acc ->
            parsed.accountHint != null && acc.name.contains(parsed.accountHint, ignoreCase = true)
        } ?: activeAccounts.first()

        val pending = PendingAssistantAction.PayLiability(
            liability = targetLiab,
            account = account,
            paymentMinor = payAmount,
            paymentMethod = if (account.accountType == "BANK") PaymentMethod.BANK_TRANSFER else PaymentMethod.CASH
        )
        return AssistantExecutionOutcome.Reply(
            text = buildString {
                appendLine("تم تجهيز عملية سداد / تصفية الالتزام — يرجى التأكيد قبل التنفيذ:")
                pending.summaryLines.forEach { appendLine("• $it") }
            }.trim(),
            pendingAction = pending
        )
    }

    private fun prepareCreateReceivable(parsed: ParsedAssistantCommand): AssistantExecutionOutcome {
        val amountMinor = parsed.amountMinor
        if (amountMinor == null || amountMinor <= 0L) {
            return AssistantExecutionOutcome.Reply(
                "لتسجيل حساب لينا عند شخص، اذكر المبلغ والاسم (مثال: «لينا عند سالم ألفين جنيه»)."
            )
        }
        val pending = PendingAssistantAction.CreateReceivable(
            partyName = parsed.partyName.ifBlank { parsed.creditorName },
            amountMinor = amountMinor,
            currency = parsed.currency,
            scope = parsed.liabilityScope ?: FinancialScope.COMPANY,
            description = parsed.description.ifBlank { "حساب لينا: ${parsed.rawText}" }
        )
        return AssistantExecutionOutcome.Reply(
            text = buildString {
                appendLine("تم تجهيز تسجيل حساب لينا — راجع وأكّد للحفظ:")
                pending.summaryLines.forEach { appendLine("• $it") }
            }.trim(),
            pendingAction = pending
        )
    }

    private suspend fun prepareChooseTransactionKind(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val amountMinor = parsed.amountMinor ?: return AssistantExecutionOutcome.Reply(
            "اذكر المبلغ بوضوح بالأرقام أو الكلام (مثال: «خمسة»، «خمسين جنيه»، «صرفت 500»)."
        )
        val activeAccounts = snapshot.accounts.filter { !it.archived }.ifEmpty {
            listOf(repository.ensureDefaultAccount(FinancialScope.COMPANY))
        }
        val chosenAccount = activeAccounts.first()
        val pending = PendingAssistantAction.ChooseTransactionKind(
            amountMinor = amountMinor,
            currency = parsed.currency.ifBlank { chosenAccount.currency },
            description = parsed.description.ifBlank { parsed.rawText },
            rawPrompt = parsed.rawText,
            account = chosenAccount
        )
        return AssistantExecutionOutcome.Reply(
            text = "سمعت المبلغ: ${MoneyMath.formatMoney(amountMinor, pending.currency)} — اختر التصنيف بالأسفل (اللي داخل، اللي خارج، علينا، أو لينا) ثم اضغط تأكيد.",
            pendingAction = pending
        )
    }

    private suspend fun prepareCreateTransaction(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val targetScope = parsed.scope ?: TxScope.COMPANY
        val defaultScope = if (targetScope == TxScope.PERSONAL) FinancialScope.PERSONAL else FinancialScope.COMPANY
        val activeAccounts = snapshot.accounts.filter { !it.archived }.ifEmpty {
            listOf(repository.ensureDefaultAccount(defaultScope))
        }

        val amountMinor = parsed.amountMinor
        if (amountMinor == null || amountMinor <= 0L) {
            return AssistantExecutionOutcome.Reply(
                "يرجى تحديد قيمة المبلغ بشكل واضح لتسجيل العملية (مثال: «سجّل مصروف 250 جنيه نقل بضاعة»)."
            )
        }

        val scopeMatched = activeAccounts.filter {
            (targetScope == TxScope.PERSONAL && it.scope == FinancialScope.PERSONAL.name) ||
                (targetScope != TxScope.PERSONAL && it.scope == FinancialScope.COMPANY.name)
        }

        val hintMatched = parsed.accountHint?.let { hint ->
            activeAccounts.firstOrNull { acc ->
                acc.name.contains(hint, ignoreCase = true) ||
                    (hint == "بنك" && acc.accountType == "BANK") ||
                    (hint == "خزينة" && acc.accountType == "CASHBOX") ||
                    (hint == "محفظة" && acc.accountType == "WALLET")
            }
        }

        val chosenAccount = hintMatched ?: scopeMatched.firstOrNull() ?: activeAccounts.first()
        val effectiveScope = if (chosenAccount.scope == FinancialScope.PERSONAL.name) TxScope.PERSONAL else TxScope.COMPANY

        val matchedProject = parsed.projectHint?.let { pHint ->
            snapshot.projects.firstOrNull { it.name.contains(pHint, ignoreCase = true) }
        }

        val pending = PendingAssistantAction.CreateTransaction(
            txType = parsed.txType ?: TransactionType.EXPENSE,
            scope = effectiveScope,
            amountMinor = amountMinor,
            currency = chosenAccount.currency,
            category = parsed.category.ifBlank { "تشغيل عام" },
            description = parsed.description.ifBlank { "${(parsed.txType ?: TransactionType.EXPENSE).arabicLabel} عبر المساعد الذكي" },
            paymentMethod = if (chosenAccount.accountType == "BANK") PaymentMethod.BANK_TRANSFER else if (chosenAccount.accountType == "WALLET") PaymentMethod.WALLET else PaymentMethod.CASH,
            account = chosenAccount,
            project = matchedProject
        )

        return AssistantExecutionOutcome.Reply(
            text = buildString {
                appendLine("تم تجهيز المعاملة التالية — يرجى التأكيد قبل الحفظ الفعلي:")
                pending.summaryLines.forEach { appendLine("• $it") }
            }.trim(),
            pendingAction = pending
        )
    }

    private fun prepareEditTransaction(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val activeTxs = snapshot.transactions.filter { it.status != TransactionStatus.VOIDED.name }
        if (activeTxs.isEmpty()) {
            return AssistantExecutionOutcome.Reply("لا توجد معاملات مسجلة حالياً في قاعدة البيانات لتعديلها.")
        }

        val target = when {
            parsed.targetTxNumber != null -> activeTxs.firstOrNull {
                it.txNumber.equals(parsed.targetTxNumber, ignoreCase = true)
            }
            parsed.useLatestTx -> activeTxs.firstOrNull()
            else -> null
        } ?: return AssistantExecutionOutcome.Reply(
            "يرجى تحديد رقم المعاملة (مثل ${activeTxs.first().txNumber}) أو ذكر «آخر معاملة» مع التعديل المطلوب."
        )

        val newAmount = parsed.amountMinor?.takeIf { it > 0L } ?: target.amountMinor
        val newDesc = parsed.newDescription?.takeIf { it.isNotBlank() } ?: target.description
        if (newAmount == target.amountMinor && newDesc == target.description) {
            return AssistantExecutionOutcome.Reply(
                "يرجى تحديد التعديل المطلوب على المعاملة ${target.txNumber} (مثل المبلغ الجديد أو الوصف الجديد)."
            )
        }

        val updated = target.copy(
            amountMinor = newAmount,
            description = newDesc,
            egpEquivalentMinor = MoneyMath.convertToEgpMinor(newAmount, target.exchangeRateScaled)
        )
        val pending = PendingAssistantAction.EditTransaction(original = target, updated = updated)
        return AssistantExecutionOutcome.Reply(
            text = buildString {
                appendLine("ملخص تعديل المعاملة قبل الاعتماد:")
                pending.summaryLines.forEach { appendLine("• $it") }
            }.trim(),
            pendingAction = pending
        )
    }

    private fun prepareDeleteTransaction(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val activeTxs = snapshot.transactions.filter { it.status != TransactionStatus.VOIDED.name }
        if (activeTxs.isEmpty()) {
            return AssistantExecutionOutcome.Reply("لا توجد معاملات مسجلة في قاعدة البيانات لحذفها.")
        }

        val target = when {
            parsed.targetTxNumber != null -> activeTxs.firstOrNull {
                it.txNumber.equals(parsed.targetTxNumber, ignoreCase = true)
            }
            parsed.useLatestTx -> activeTxs.firstOrNull()
            else -> null
        } ?: return AssistantExecutionOutcome.Reply(
            "لم يتم العثور على المعاملة المطلوبة. يرجى كتابة رقم العملية الصحيح (مثال: ${activeTxs.first().txNumber}) أو قول «احذف آخر معاملة»."
        )

        val pending = PendingAssistantAction.DeleteTransaction(target = target)
        return AssistantExecutionOutcome.Reply(
            text = buildString {
                appendLine("يرجى تأكيد حذف المعاملة التالية (سيتم عكس أثرها على الأرصدة):")
                pending.summaryLines.forEach { appendLine("• $it") }
            }.trim(),
            pendingAction = pending
        )
    }

    private fun formatTreasuryBalances(snapshot: LiveFinancialSnapshot): String {
        val activeAccounts = snapshot.accounts.filter { !it.archived }
        if (activeAccounts.isEmpty()) {
            return "لا توجد حسابات أو خزائن مسجلة حالياً في قاعدة البيانات. أضف خزينة أو حساباً بنكياً أولاً."
        }
        val companyAccounts = activeAccounts.filter { it.scope == FinancialScope.COMPANY.name }
        val personalAccounts = activeAccounts.filter { it.scope == FinancialScope.PERSONAL.name }

        return buildString {
            appendLine("أرصدة الخزائن والحسابات الفعلية (من قاعدة البيانات):")
            appendLine("\n1) حسابات الشركة اللوجستية (${companyAccounts.size}):")
            if (companyAccounts.isEmpty()) {
                appendLine("• لا توجد حسابات مسجلة للشركة.")
            } else {
                companyAccounts.forEach {
                    appendLine("• ${it.name}: ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
                }
                appendLine("إجمالي سيولة الشركة: ${MoneyMath.formatMoney(snapshot.overview.company.cashAvailableMinor)}")
            }

            appendLine("\n2) الحسابات الشخصية للمالك (${personalAccounts.size}):")
            if (personalAccounts.isEmpty()) {
                appendLine("• لا توجد حسابات شخصية مسجلة.")
            } else {
                personalAccounts.forEach {
                    appendLine("• ${it.name}: ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
                }
                appendLine("إجمالي السيولة الشخصية: ${MoneyMath.formatMoney(snapshot.overview.personal.cashAvailableMinor)}")
            }

            appendLine("\n• الإجمالي المجمع للسيولة المتاحة: ${MoneyMath.formatMoney(snapshot.overview.totalCashAvailableMinor)}")
        }.trim()
    }

    private fun formatIncomeExpenseTotals(snapshot: LiveFinancialSnapshot): String {
        val activeTxs = snapshot.transactions.filter { it.status != TransactionStatus.VOIDED.name }
        val ov = snapshot.overview
        val companyNet = ov.company.operationalIncomeMinor - ov.company.operationalExpenseMinor
        val personalNet = ov.personal.operationalIncomeMinor - ov.personal.operationalExpenseMinor
        return buildString {
            appendLine("إجمالي الإيرادات والمصروفات المسجلة (من ${activeTxs.size} معاملة فعلية، مع استبعاد التحويلات الداخلية):")
            appendLine("\n• الشركة اللوجستية:")
            appendLine("  - الإيرادات التشغيلية: ${MoneyMath.formatMoney(ov.company.operationalIncomeMinor)}")
            appendLine("  - المصروفات التشغيلية: ${MoneyMath.formatMoney(ov.company.operationalExpenseMinor)}")
            appendLine("  - صافي التشغيل للشركة: ${MoneyMath.formatMoney(companyNet)}")
            appendLine("\n• الحساب الشخصي للمالك:")
            appendLine("  - الإيرادات الشخصية: ${MoneyMath.formatMoney(ov.personal.operationalIncomeMinor)}")
            appendLine("  - المصروفات الشخصية: ${MoneyMath.formatMoney(ov.personal.operationalExpenseMinor)}")
            appendLine("  - صافي الشخصي: ${MoneyMath.formatMoney(personalNet)}")
            appendLine("\n• الإجمالي المجمع:")
            appendLine("  - إجمالي الإيرادات المجمعة: ${MoneyMath.formatMoney(ov.combinedIncomeEliminatedMinor)}")
            appendLine("  - إجمالي المصروفات المجمعة: ${MoneyMath.formatMoney(ov.combinedExpenseEliminatedMinor)}")
        }.trim()
    }

    private fun formatRecentTransactions(snapshot: LiveFinancialSnapshot, limit: Int): String {
        val activeTxs = snapshot.transactions.filter { it.status != TransactionStatus.VOIDED.name }
        if (activeTxs.isEmpty()) {
            return "لا توجد معاملات مالية مسجلة حتى الآن في قاعدة البيانات."
        }
        val slice = activeTxs.take(limit.coerceIn(1, 25))
        return buildString {
            appendLine("آخر ${slice.size} معاملات مالية مسجلة (من إجمالي ${activeTxs.size}):")
            slice.forEachIndexed { idx, tx ->
                val typeLabel = TransactionType.safeValueOf(tx.txType).arabicLabel
                val scopeLabel = TxScope.safeValueOf(tx.scope).arabicLabel
                appendLine("${idx + 1}. [${tx.txNumber}] $typeLabel ($scopeLabel) • ${MoneyMath.formatMoney(tx.amountMinor, tx.currency)}")
                appendLine("   الحساب: ${tx.accountName} • التاريخ: ${MoneyMath.formatDate(tx.txDateMillis)}")
                appendLine("   البيان: ${tx.description}")
            }
        }.trim()
    }

    private fun formatContactsReport(snapshot: LiveFinancialSnapshot, filter: ContactType?): String {
        val filtered = when (filter) {
            ContactType.CUSTOMER -> snapshot.contacts.filter {
                it.contactType == ContactType.CUSTOMER.name || it.contactType == ContactType.CONTRACTING_ENTITY.name
            }
            ContactType.SUPPLIER -> snapshot.contacts.filter {
                it.contactType == ContactType.SUPPLIER.name
            }
            else -> snapshot.contacts
        }
        if (filtered.isEmpty()) {
            return "لا توجد حسابات عملاء أو موردين مسجلة حالياً في قاعدة البيانات."
        }
        val totalReceivables = filtered
            .filter { it.contactType == ContactType.CUSTOMER.name || it.contactType == ContactType.CONTRACTING_ENTITY.name }
            .sumOf { it.remainingBalanceMinor }
        val totalPayables = filtered
            .filter { it.contactType == ContactType.SUPPLIER.name }
            .sumOf { it.remainingBalanceMinor }

        return buildString {
            appendLine("حسابات العملاء والموردين الفعلية (${filtered.size} جهة):")
            filtered.take(20).forEach { c ->
                val typeAr = ContactType.safeValueOf(c.contactType).arabicLabel
                appendLine("• ${c.name} [$typeAr]: فواتير ${MoneyMath.formatMoney(c.totalInvoicedMinor, c.currency)} | مسدد ${MoneyMath.formatMoney(c.totalPaidMinor, c.currency)} | المتبقي ${MoneyMath.formatMoney(c.remainingBalanceMinor, c.currency)}")
            }
            appendLine("\n• إجمالي أرصدة العملاء: ${MoneyMath.formatMoney(totalReceivables)}")
            appendLine("• إجمالي أرصدة الموردين: ${MoneyMath.formatMoney(totalPayables)}")
        }.trim()
    }

    private fun formatLiabilitiesReport(
        snapshot: LiveFinancialSnapshot,
        scopeFilter: FinancialScope?
    ): String {
        val list = if (scopeFilter != null) {
            snapshot.liabilities.filter { it.scope == scopeFilter.name }
        } else {
            snapshot.liabilities
        }
        if (list.isEmpty()) {
            return "لا توجد التزامات أو ديون مسجلة حالياً في قاعدة البيانات."
        }
        val companyRemaining = snapshot.liabilities
            .filter { it.scope == FinancialScope.COMPANY.name && it.status != LiabilityStatus.SETTLED.name }
            .sumOf { it.remainingAmountMinor }
        val personalRemaining = snapshot.liabilities
            .filter { it.scope == FinancialScope.PERSONAL.name && it.status != LiabilityStatus.SETTLED.name }
            .sumOf { it.remainingAmountMinor }

        return buildString {
            appendLine("الالتزامات والديون المسجلة (${list.size}):")
            list.take(20).forEachIndexed { idx, l ->
                val scLabel = FinancialScope.safeValueOf(l.scope).arabicLabel
                val stLabel = LiabilityStatus.safeValueOf(l.status).arabicLabel
                appendLine("${idx + 1}. ${l.title} (${l.creditorName}) [$scLabel • $stLabel]")
                appendLine("   الأصلي: ${MoneyMath.formatMoney(l.originalAmountMinor, l.currency)} | المتبقي: ${MoneyMath.formatMoney(l.remainingAmountMinor, l.currency)} | الاستحقاق: ${MoneyMath.formatDate(l.dueDateMillis)}")
            }
            appendLine("\n• إجمالي التزامات الشركة المتبقية: ${MoneyMath.formatMoney(companyRemaining)}")
            appendLine("• إجمالي الالتزامات الشخصية المتبقية: ${MoneyMath.formatMoney(personalRemaining)}")
        }.trim()
    }

    private fun formatPeriodReport(
        snapshot: LiveFinancialSnapshot,
        startMillis: Long?,
        endMillis: Long?,
        periodLabel: String
    ): String {
        val activeTxs = snapshot.transactions.filter { tx ->
            tx.status != TransactionStatus.VOIDED.name &&
                (startMillis == null || tx.txDateMillis >= startMillis) &&
                (endMillis == null || tx.txDateMillis <= endMillis)
        }
        val companyIncome = activeTxs.filter {
            it.scope == TxScope.COMPANY.name && TransactionType.safeValueOf(it.txType).isOperationalIncome
        }.sumOf { it.egpEquivalentMinor }
        val companyExpense = activeTxs.filter {
            it.scope == TxScope.COMPANY.name && TransactionType.safeValueOf(it.txType).isOperationalExpense
        }.sumOf { it.egpEquivalentMinor }
        val personalIncome = activeTxs.filter {
            it.scope == TxScope.PERSONAL.name && TransactionType.safeValueOf(it.txType).isOperationalIncome
        }.sumOf { it.egpEquivalentMinor }
        val personalExpense = activeTxs.filter {
            it.scope == TxScope.PERSONAL.name && TransactionType.safeValueOf(it.txType).isOperationalExpense
        }.sumOf { it.egpEquivalentMinor }
        val transferCount = activeTxs.count {
            val t = TransactionType.safeValueOf(it.txType)
            t == TransactionType.INTERNAL_TRANSFER || t == TransactionType.OWNER_CONTRIBUTION || t == TransactionType.OWNER_WITHDRAWAL
        }
        val rangeDesc = if (startMillis != null && endMillis != null) {
            "${MoneyMath.formatDate(startMillis)} إلى ${MoneyMath.formatDate(endMillis)}"
        } else {
            "كامل السجل"
        }
        val topCategories = activeTxs
            .filter { TransactionType.safeValueOf(it.txType).isOperationalExpense }
            .groupBy { it.category.ifBlank { "غير مصنف" } }
            .mapValues { (_, list) -> list.sumOf { it.egpEquivalentMinor } }
            .entries
            .sortedByDescending { it.value }
            .take(5)

        return buildString {
            appendLine("التقرير المالي الفعلي ($periodLabel)")
            appendLine("• الفترة الزمنية: $rangeDesc")
            appendLine("• المصدر: السجلات الفعلية بقاعدة البيانات (${activeTxs.size} معاملة)")
            if (activeTxs.isEmpty()) {
                appendLine("• لا توجد معاملات مسجلة خلال هذه الفترة.")
            } else {
                appendLine("\nالشركة اللوجستية:")
                appendLine("  - الإيرادات: ${MoneyMath.formatMoney(companyIncome)}")
                appendLine("  - المصروفات: ${MoneyMath.formatMoney(companyExpense)}")
                appendLine("  - الصافي التشغيلي: ${MoneyMath.formatMoney(companyIncome - companyExpense)}")
                appendLine("\nالحساب الشخصي:")
                appendLine("  - الإيرادات: ${MoneyMath.formatMoney(personalIncome)}")
                appendLine("  - المصروفات: ${MoneyMath.formatMoney(personalExpense)}")
                if (transferCount > 0) {
                    appendLine("\n• تحويلات داخلية مستبعدة من الإيرادات والمصروفات: $transferCount معاملة")
                }
                if (topCategories.isNotEmpty()) {
                    appendLine("\nأعلى بنود المصروفات:")
                    topCategories.forEach { (cat, amt) ->
                        appendLine("  - $cat: ${MoneyMath.formatMoney(amt)}")
                    }
                }
            }
        }.trim()
    }

    fun parseCommand(
        rawText: String,
        pendingAction: PendingAssistantAction? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedAssistantCommand {
        val arabicNormalizedNumbers = normalizeNumerals(rawText.trim())
        val norm = normalizeArabic(arabicNormalizedNumbers)

        if (pendingAction != null) {
            if (norm in CONFIRM_WORDS || norm.startsWith("اكد") || norm.startsWith("تاكيد") || norm.startsWith("نعم") || norm.startsWith("موافق") || norm.startsWith("نفذ")) {
                if (pendingAction is PendingAssistantAction.CreateLiability && pendingAction.needsMissingDetails) {
                    // Cannot confirm until required creditor/title are supplied
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.COMPLETE_PENDING_LIABILITY,
                        rawText = rawText,
                        normalizedText = norm
                    )
                }
                return ParsedAssistantCommand(ParsedIntentKind.CONFIRM_PENDING, rawText, norm)
            }
            if (norm in CANCEL_WORDS || norm.startsWith("الغ") || norm.startsWith("تراجع") || norm.startsWith("ارفض")) {
                return ParsedAssistantCommand(ParsedIntentKind.CANCEL_PENDING, rawText, norm)
            }
            if (pendingAction is PendingAssistantAction.CreateLiability && pendingAction.needsMissingDetails) {
                val isUnrelatedQuery = hasAnyWord(norm, QUERY_HINTS) &&
                    (norm.contains("رصيد") || norm.contains("معاملات") || norm.contains("تقرير") || norm.contains("ايرادات"))
                if (!isUnrelatedQuery) {
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.COMPLETE_PENDING_LIABILITY,
                        rawText = rawText,
                        normalizedText = norm
                    )
                }
            }
            if (pendingAction is PendingAssistantAction.ChooseTransactionKind) {
                val chosenTxType = when {
                    EXPENSE_KEYWORDS.any { norm.contains(it) } || norm.contains("خارج") -> TransactionType.EXPENSE
                    INCOME_KEYWORDS.any { norm.contains(it) } || norm.contains("داخل") -> TransactionType.INCOME
                    else -> null
                }
                if (chosenTxType != null) {
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.PREPARE_CREATE_TX,
                        rawText = pendingAction.rawPrompt,
                        normalizedText = norm,
                        txType = chosenTxType,
                        scope = TxScope.COMPANY,
                        currency = pendingAction.currency,
                        amountMinor = pendingAction.amountMinor,
                        description = pendingAction.description,
                        category = if (chosenTxType == TransactionType.INCOME) "اللي داخل" else "اللي خارج"
                    )
                }
                if (norm.contains("علينا") || norm.contains("عليا") || norm.contains("دين") || norm.contains("التزام")) {
                    val (_, creditor) = extractLiabilityTitleAndCreditor(arabicNormalizedNumbers)
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.PREPARE_CREATE_LIABILITY,
                        rawText = rawText,
                        normalizedText = norm,
                        amountMinor = pendingAction.amountMinor,
                        currency = pendingAction.currency,
                        liabilityScope = FinancialScope.COMPANY,
                        liabilityScopeExplicit = false,
                        liabilityCategory = LiabilityCategory.COMPANY_DEBT,
                        liabilityTitle = if (creditor.isNotBlank()) "دين لصالح $creditor" else pendingAction.description,
                        creditorName = creditor
                    )
                }
                if (norm.contains("لينا") || norm.contains("ليا") || norm.contains("لي عند") || norm.contains("مستحق")) {
                    val party = extractReceivableParty(arabicNormalizedNumbers)
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.PREPARE_CREATE_RECEIVABLE,
                        rawText = rawText,
                        normalizedText = norm,
                        amountMinor = pendingAction.amountMinor,
                        currency = pendingAction.currency,
                        partyName = party,
                        description = pendingAction.description
                    )
                }
            }
        }

        val txNumberMatch = TX_NUMBER_REGEX.find(arabicNormalizedNumbers)?.value?.uppercase(Locale.US)
        val textWithoutTxNumber = if (txNumberMatch != null) {
            arabicNormalizedNumbers.replace(txNumberMatch, " ")
        } else {
            arabicNormalizedNumbers
        }
        val useLatestTx = norm.contains("اخر معامله") || norm.contains("اخر عمليه") || norm.contains("المعامله الاخيره") || norm.contains("العمليه الاخيره")

        val hasExplicitRecordVerb = CREATE_VERBS.any { hasWord(norm, it) }
        val hasPayVerb = PAY_VERBS.any { hasWord(norm, it) }
        val mentionsOnMe = norm.contains("عليا") || norm.contains("علينا") || norm.contains("له عندي")
        val mentionsReceivable = norm.contains("لينا عند") || norm.contains("ليا عند") || norm.contains("لي عند") ||
            norm.contains("مستحق لينا") || norm.contains("حساب لينا") ||
            ((norm.contains("لينا") || norm.contains("ليا")) && norm.contains("عند"))
        val mentionsLiability = LIABILITY_KEYWORDS.any { matchesArabicKeywordToken(norm, it) } ||
            (mentionsOnMe && !mentionsReceivable)
        val isQuery = !hasExplicitRecordVerb && !hasPayVerb && hasAnyWord(norm, QUERY_HINTS)

        val hasDeleteVerb = DELETE_VERBS.any { hasWord(norm, it) }
        val hasEditVerb = EDIT_VERBS.any { hasWord(norm, it) }
        val hasPlanningCue = hasAnyWord(norm, listOf("رتب", "حلل", "تحليل", "اقترح", "خطه", "اولويه", "مخاطر", "تقييم", "قيم", "قارن", "اشرح", "فهمني"))
        val hasAnalyticalOrHelpCue = hasPlanningCue ||
            ANALYTICAL_HINTS.any { matchesArabicKeywordToken(norm, it) || (it.contains(' ') && norm.contains(it)) } ||
            QUESTION_STARTERS.any { hasWord(norm, it) } ||
            norm.endsWith("?") ||
            norm.endsWith("؟")

        // Delete Transaction
        if (hasDeleteVerb &&
            (norm.contains("معامله") || norm.contains("عمليه") || norm.contains("قيد") || txNumberMatch != null)
        ) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.PREPARE_DELETE_TX,
                rawText = rawText,
                normalizedText = norm,
                targetTxNumber = txNumberMatch,
                useLatestTx = useLatestTx
            )
        }

        // Edit Transaction
        if (hasEditVerb &&
            (norm.contains("معامله") || norm.contains("عمليه") || norm.contains("قيد") || txNumberMatch != null)
        ) {
            val newAmt = extractAmountMinor(textWithoutTxNumber)
            val newDesc = extractEditDescription(arabicNormalizedNumbers)
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.PREPARE_EDIT_TX,
                rawText = rawText,
                normalizedText = norm,
                amountMinor = newAmt,
                targetTxNumber = txNumberMatch,
                useLatestTx = useLatestTx,
                newDescription = newDesc
            )
        }

        // Open-ended, analytical, strategic, or app-help questions go to real Gemini (unless user explicitly issued a record/pay/delete/edit command)
        if ((hasPlanningCue || (hasAnalyticalOrHelpCue && !hasPayVerb)) && !hasExplicitRecordVerb && !hasDeleteVerb && !hasEditVerb) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.ANALYTICAL_OR_OPEN,
                rawText = rawText,
                normalizedText = norm
            )
        }

        // Settlement ("تصفية" / "تسوية" / "سداد") without explicit liability word
        if (hasPayVerb && !mentionsLiability && !mentionsReceivable) {
            val extractedAmt = extractAmountMinor(textWithoutTxNumber)
            if (extractedAmt != null && extractedAmt > 0L) {
                val (_, creditor) = extractLiabilityTitleAndCreditor(textWithoutTxNumber)
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_PAY_LIABILITY,
                    rawText = rawText,
                    normalizedText = norm,
                    amountMinor = extractedAmt,
                    creditorName = creditor
                )
            }
        }

        // Receivable ("لينا عند سالم الفين جنيه")
        if (mentionsReceivable && !isQuery) {
            val extractedAmt = extractAmountMinor(textWithoutTxNumber)
            val party = extractReceivableParty(textWithoutTxNumber)
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.PREPARE_CREATE_RECEIVABLE,
                rawText = rawText,
                normalizedText = norm,
                amountMinor = extractedAmt,
                currency = extractCurrency(norm),
                partyName = party,
                liabilityScope = if (norm.contains("شخصي")) FinancialScope.PERSONAL else FinancialScope.COMPANY,
                description = cleanTransactionDescription(arabicNormalizedNumbers).ifBlank { rawText }
            )
        }

        // Liabilities: Query, Pay, or Create
        if (mentionsLiability) {
            val explicitScope = when {
                norm.contains("شخصي") || norm.contains("شخصيه") || norm.contains("لنفسي") || norm.contains("خاص") -> FinancialScope.PERSONAL
                norm.contains("شرك") || norm.contains("عمل") || norm.contains("مورد") -> FinancialScope.COMPANY
                else -> null
            }
            val extractedAmt = extractAmountMinor(textWithoutTxNumber)

            if (isQuery || (!hasExplicitRecordVerb && !hasPayVerb && extractedAmt == null)) {
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.QUERY_LIABILITIES,
                    rawText = rawText,
                    normalizedText = norm,
                    liabilityScope = explicitScope
                )
            }

            if (hasPayVerb && !norm.contains("جديد")) {
                val accountHint = when {
                    norm.contains("بنك") -> "بنك"
                    norm.contains("محفظه") -> "محفظة"
                    norm.contains("خزينه") || norm.contains("خزنه") -> "خزينة"
                    else -> null
                }
                val (_, creditor) = extractLiabilityTitleAndCreditor(textWithoutTxNumber)
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_PAY_LIABILITY,
                    rawText = rawText,
                    normalizedText = norm,
                    amountMinor = extractedAmt,
                    creditorName = creditor,
                    accountHint = accountHint
                )
            }

            if (hasExplicitRecordVerb || extractedAmt != null) {
                val resolvedScope = explicitScope ?: FinancialScope.COMPANY
                val category = inferLiabilityCategory(norm, resolvedScope)
                val currency = extractCurrency(norm)
                val (liabTitle, creditor) = extractLiabilityTitleAndCreditor(textWithoutTxNumber)
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_CREATE_LIABILITY,
                    rawText = rawText,
                    normalizedText = norm,
                    amountMinor = extractedAmt,
                    currency = currency,
                    liabilityScope = resolvedScope,
                    liabilityScopeExplicit = explicitScope != null,
                    liabilityCategory = category,
                    liabilityTitle = liabTitle,
                    creditorName = creditor
                )
            }
        }

        // Report extraction (explicit report requests only)
        val explicitReportCommand = hasAnyWord(norm, listOf("استخرج", "اعرض", "عرض", "هات", "اطبع", "صدر")) &&
            (norm.contains("تقرير") || norm.contains("كشف مالي"))
        val directReportPhrase = norm.contains("تقرير اليوم") ||
            norm.contains("تقرير امس") ||
            norm.contains("تقرير الشهر") ||
            norm.contains("تقرير الاسبوع") ||
            norm.contains("تقرير السنه") ||
            norm.contains("كشف مالي")
        if (!hasExplicitRecordVerb && (explicitReportCommand || directReportPhrase)) {
            val (start, end, label) = extractReportPeriod(arabicNormalizedNumbers, norm, nowMillis)
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.GENERATE_PERIOD_REPORT,
                rawText = rawText,
                normalizedText = norm,
                reportStartMillis = start,
                reportEndMillis = end,
                reportPeriodLabel = label
            )
        }

        // Recent transactions query
        val mentionsTxCollection = norm.contains("معاملات") ||
            norm.contains("عمليات") ||
            norm.contains("حركات") ||
            norm.contains("سجل المعاملات") ||
            norm.contains("سجل العمليات")
        val hasRecentOrListWord = hasAnyWord(norm, listOf("اخر", "الاخيره", "احدث", "اعرض", "عرض", "وريني", "هات", "قائمه"))
        if (!hasExplicitRecordVerb && mentionsTxCollection && hasRecentOrListWord) {
            val count = extractIntegerCount(textWithoutTxNumber) ?: 5
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_RECENT_TRANSACTIONS,
                rawText = rawText,
                normalizedText = norm,
                recentLimit = count.coerceIn(1, 25)
            )
        }

        // Contacts query (customers & suppliers)
        val mentionsCustomers = norm.contains("عملاء") || norm.contains("العملاء")
        val mentionsSuppliers = norm.contains("موردين") || norm.contains("الموردين")
        val mentionsContacts = norm.contains("الجهات") || norm.contains("حسابات العملاء")
        if ((mentionsCustomers || mentionsSuppliers || mentionsContacts) && !hasExplicitRecordVerb && hasAnyWord(norm, QUERY_HINTS)) {
            val filter = when {
                mentionsCustomers && !mentionsSuppliers -> ContactType.CUSTOMER
                mentionsSuppliers && !mentionsCustomers -> ContactType.SUPPLIER
                else -> null
            }
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_CONTACTS,
                rawText = rawText,
                normalizedText = norm,
                contactFilter = filter
            )
        }

        // Explicit balance & totals queries (only when user actually asks for balances/totals, not general chat)
        val isExplicitQueryCommand = !hasExplicitRecordVerb && hasAnyWord(norm, QUERY_HINTS)
        if (isExplicitQueryCommand && (norm.contains("ايرادات") || norm.contains("مصروفات") || norm.contains("مصاريف") || norm.contains("ارباح") || norm.contains("صافي الربح"))) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_INCOME_EXPENSE_TOTALS,
                rawText = rawText,
                normalizedText = norm
            )
        }

        // Treasury balance query
        if (isExplicitQueryCommand && (norm.contains("رصيد") || norm.contains("خزينه") || norm.contains("خزنه") || norm.contains("سيوله") || norm.contains("معايا كام") || norm.contains("فلوس"))) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_TREASURY_BALANCE,
                rawText = rawText,
                normalizedText = norm
            )
        }

        // Create Expense / Income transaction OR bare spoken/numeric amount ("سجل لي خمسة" / "خمسة")
        val isExpenseIntent = EXPENSE_KEYWORDS.any { norm.contains(it) }
        val isIncomeIntent = INCOME_KEYWORDS.any { norm.contains(it) }
        val quickAmountMinor = if (!isQuery && !hasAnyWord(norm, ANALYTICAL_HINTS)) {
            extractAmountMinor(textWithoutTxNumber)
        } else null

        if (hasExplicitRecordVerb || isExpenseIntent || isIncomeIntent || (quickAmountMinor != null && quickAmountMinor > 0L && norm.split(' ').size <= 6)) {
            val extractedAmount = quickAmountMinor ?: extractAmountMinor(textWithoutTxNumber)
            val txType = when {
                norm.contains("تحصيل") || norm.contains("قبضت") || norm.contains("حصلت") -> TransactionType.COLLECTION
                norm.contains("سداد مورد") || norm.contains("دفعت للمورد") -> TransactionType.SUPPLIER_PAYMENT
                isIncomeIntent && !isExpenseIntent -> TransactionType.INCOME
                isExpenseIntent -> TransactionType.EXPENSE
                else -> null
            }

            if (txType != null) {
                if (extractedAmount == null || extractedAmount <= 0L) {
                    return ParsedAssistantCommand(
                        kind = ParsedIntentKind.UNKNOWN_NEEDS_CLARIFICATION,
                        rawText = rawText,
                        normalizedText = norm,
                        clarificationReason = "لتسجيل ${txType.arabicLabel}، يرجى تحديد المبلغ (مثال: «سجّل ${txType.arabicLabel} 500 جنيه» أو «صرفت خمسمية»)."
                    )
                }

                val scope = if (norm.contains("شخصي") || norm.contains("محفظتي") || norm.contains("خاص")) {
                    TxScope.PERSONAL
                } else {
                    TxScope.COMPANY
                }
                val accountHint = when {
                    norm.contains("بنك") -> "بنك"
                    norm.contains("محفظه") -> "محفظة"
                    norm.contains("خزينه") || norm.contains("خزنه") -> "خزينة"
                    else -> null
                }
                val cleanDesc = cleanTransactionDescription(arabicNormalizedNumbers)
                val category = inferCategory(norm, txType)
                val currency = extractCurrency(norm)
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_CREATE_TX,
                    rawText = rawText,
                    normalizedText = norm,
                    txType = txType,
                    scope = scope,
                    currency = currency,
                    amountMinor = extractedAmount,
                    accountHint = accountHint,
                    description = cleanDesc.ifBlank { "${txType.arabicLabel}: $rawText" },
                    category = category
                )
            } else if (extractedAmount != null && extractedAmount > 0L) {
                val cleanDesc = cleanTransactionDescription(arabicNormalizedNumbers)
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_CHOOSE_TX_KIND,
                    rawText = rawText,
                    normalizedText = norm,
                    currency = extractCurrency(norm),
                    amountMinor = extractedAmount,
                    description = cleanDesc.ifBlank { rawText }
                )
            }
        }

        // Analytical / strategic / open-ended financial questions
        if (ANALYTICAL_HINTS.any { norm.contains(it) } || norm.endsWith("?") || norm.endsWith("؟") || norm.split(" ").size >= 4) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.ANALYTICAL_OR_OPEN,
                rawText = rawText,
                normalizedText = norm
            )
        }

        return ParsedAssistantCommand(
            kind = ParsedIntentKind.UNKNOWN_NEEDS_CLARIFICATION,
            rawText = rawText,
            normalizedText = norm
        )
    }

    private fun extractCurrency(norm: String): String = when {
        norm.contains("دولار") || norm.contains("usd") -> "USD"
        norm.contains("ريال") || norm.contains("sar") -> "SAR"
        norm.contains("يورو") || norm.contains("eur") -> "EUR"
        else -> "EGP"
    }

    private fun inferLiabilityCategory(norm: String, scope: FinancialScope): LiabilityCategory = when {
        norm.contains("شيك") -> LiabilityCategory.OUTSTANDING_CHECK
        norm.contains("كمبياله") || norm.contains("ايصال امانه") -> LiabilityCategory.PROMISSORY_NOTE
        norm.contains("قسط") || norm.contains("اقساط") -> LiabilityCategory.INSTALLMENT
        norm.contains("قرض") || norm.contains("بنك") -> LiabilityCategory.BANK_LOAN
        norm.contains("مورد") -> LiabilityCategory.SUPPLIER_BALANCE
        norm.contains("ايجار") -> LiabilityCategory.RENT
        norm.contains("راتب") || norm.contains("رواتب") -> LiabilityCategory.SALARIES
        norm.contains("ضريب") -> LiabilityCategory.TAXES_GOV
        scope == FinancialScope.PERSONAL -> LiabilityCategory.PERSONAL_DEBT
        else -> LiabilityCategory.COMPANY_DEBT
    }

    private fun extractLiabilityTitleAndCreditor(text: String): Pair<String, String> {
        val noiseWords = setOf(
            "سجل", "سجّل", "اضف", "أضف", "اكتب", "دون", "دوّن",
            "لي", "ليا", "لينا", "لنا", "لدي", "علي", "عليا", "علينا",
            "الآن", "الان", "جديد", "جديدة", "التزام", "مالي", "دين", "قسط", "شيك", "كمبيالة",
            "بقيمة", "بقيمه", "بمبلغ", "مبلغ", "قدرها", "قدره",
            "جنيهات", "جنيه", "جنيها", "مصرى", "مصري", "دولار", "ريال", "يورو",
            "الشركة", "للشركة", "شخصي", "شخصية", "خاص"
        )

        fun stripNoise(raw: String): String {
            return raw
                .replace(AMOUNT_REGEX, " ")
                .split(Regex("\\s+"))
                .filter { tok ->
                    val cleanTok = tok.trim(' ', '-', '—', ':', '،', ',')
                    cleanTok.isNotBlank() &&
                        cleanTok !in noiseWords &&
                        !ArabicNumberParser.isStandaloneNumberWord(cleanTok)
                }
                .joinToString(" ")
                .trim(' ', '-', '—', ':', '،', ',')
        }

        // 1. Explicit "لصالح <creditor>" / "للمورد <creditor>" / "لبنك <creditor>"
        val creditorMarker = Regex("(?:^|\\s)(?:لصالح|لـ|للمورد|لبنك|عند|تجاه)\\s+([^\\-،,]+)")
        val markerMatch = creditorMarker.find(text)
        if (markerMatch != null) {
            val rawCred = stripNoise(markerMatch.groupValues[1])
            val prefix = stripNoise(text.replace(markerMatch.value, " "))
            if (rawCred.isNotBlank()) {
                val title = prefix.ifBlank { "التزام مالي - $rawCred" }
                return title to rawCred
            }
        }

        // 2. Spoken "عليا خمسمية لمحمد" -> word starting with 'ل' after an amount/debt word
        val lPrefixMarker = Regex("(?:^|\\s)ل([\\p{L}]{2,}(?:\\s+[\\p{L}]{2,})?)")
        val lMatch = lPrefixMarker.findAll(text).firstOrNull { match ->
            val wholeToken = match.value.trim()
            val normWhole = normalizeArabic(wholeToken)
            normWhole !in setOf("لي", "ليا", "لينا", "لنا", "لدي", "للشركه", "لنفسي", "لصالح", "للمورد", "لبنك")
        }
        if (lMatch != null) {
            val rawCred = stripNoise(lMatch.groupValues[1])
            val prefix = stripNoise(text.replace(lMatch.value, " "))
            if (rawCred.isNotBlank()) {
                val title = prefix.ifBlank { "دين لصالح $rawCred" }
                return title to rawCred
            }
        }

        val parts = text.split(Regex("[-—،,]+"))
            .map { stripNoise(it) }
            .filter { it.isNotBlank() && it.length >= 2 }

        return when {
            parts.size >= 2 -> parts[0] to parts[1]
            parts.size == 1 -> "التزام مالي: ${parts[0]}" to parts[0]
            else -> "" to ""
        }
    }

    private fun extractReceivableParty(text: String): String {
        val marker = Regex("(?:عند|من)\\s+([^\\-،,0-9]+)")
        val m = marker.find(text)
        if (m != null) {
            val candidate = m.groupValues[1]
                .replace(Regex("(?:بقيمة|بمبلغ|مبلغ|جنيهات|جنيه|جنيها|مصري|مصرى|دولار|ريال|الفين|ألفين|الاف|آلاف|الف|ألف|خمسه|خمسة|خمسين|خمسميه|خمسمية|عشره|عشرة|ميه|مئة|مائة).*$"), "")
                .trim()
            if (candidate.length >= 2) return candidate.split(Regex("\\s+")).take(3).joinToString(" ")
        }
        return ""
    }

    private fun extractAmountMinor(text: String): Long? =
        ArabicNumberParser.extractAmountMinor(text)

    private fun extractIntegerCount(text: String): Int? {
        val m = COUNT_REGEX.find(text)?.value ?: return null
        return m.toIntOrNull()
    }

    private fun extractEditDescription(text: String): String? {
        val regex = Regex("(?:الوصف|وصف|البيان|بيان)\\s*(?:الي|إلى|:|=)?\\s*(.+)$")
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun cleanTransactionDescription(text: String): String {
        return text
            .replace(Regex("^(?:من فضلك|لو سمحت|سجل|سجّل|تسجيل|اضف|أضف|اضافة|إضافة|قيد|اكتب|دون|دوّن)\\s*"), "")
            .trim()
            .take(200)
    }

    private fun inferCategory(norm: String, type: TransactionType): String = when {
        norm.contains("اختبار") -> "اختبار نظام"
        norm.contains("نقل") || norm.contains("شحن") || norm.contains("بنزين") || norm.contains("سولار") -> "نقل ولوجستيات"
        norm.contains("خامات") || norm.contains("مواد") || norm.contains("خضار") || norm.contains("دقيق") -> "مواد خام وبضائع"
        norm.contains("رواتب") || norm.contains("مرتب") || norm.contains("اجور") -> "رواتب وأجور"
        norm.contains("كهرباء") || norm.contains("مياه") || norm.contains("غاز") -> "طاقة ومرافق"
        norm.contains("توريد") || norm.contains("تغذيه") || norm.contains("وجبات") -> "توريد وتغذية"
        type == TransactionType.INCOME || type == TransactionType.COLLECTION -> "إيراد نشاط"
        else -> "تشغيل عام"
    }

    private fun extractReportPeriod(raw: String, norm: String, nowMillis: Long): Triple<Long?, Long?, String> {
        val explicitMatches = DATE_REGEX.findAll(raw).toList()
        if (explicitMatches.size >= 2) {
            val d1 = parseDateFlexible(explicitMatches[0].value, endOfDay = false)
            val d2 = parseDateFlexible(explicitMatches[1].value, endOfDay = true)
            if (d1 != null && d2 != null && d1 <= d2) {
                return Triple(d1, d2, "فترة محددة (${explicitMatches[0].value} - ${explicitMatches[1].value})")
            }
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when {
            norm.contains("اليوم") || norm.contains("النهارده") -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Triple(cal.timeInMillis, nowMillis, "تقرير اليوم")
            }
            norm.contains("امس") || norm.contains("امبارح") -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                Triple(start, cal.timeInMillis, "تقرير أمس")
            }
            norm.contains("اسبوع") || norm.contains("7 ايام") -> {
                Triple(nowMillis - 7L * 86_400_000L, nowMillis, "آخر 7 أيام")
            }
            norm.contains("30 يوم") -> {
                Triple(nowMillis - 30L * 86_400_000L, nowMillis, "آخر 30 يوماً")
            }
            norm.contains("شهر") -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Triple(cal.timeInMillis, nowMillis, "الشهر الحالي")
            }
            norm.contains("سنه") || norm.contains("عام") -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Triple(cal.timeInMillis, nowMillis, "العام الحالي")
            }
            else -> Triple(null, null, "كامل الفترة المسجلة")
        }
    }

    private fun parseDateFlexible(input: String, endOfDay: Boolean): Long? {
        val formats = listOf("dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "dd-MM-yyyy")
        for (pattern in formats) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed: Date? = runCatching { sdf.parse(input) }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply { time = parsed }
                if (endOfDay) {
                    cal.set(Calendar.HOUR_OF_DAY, 23)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                }
                return cal.timeInMillis
            }
        }
        return null
    }

    private fun normalizeNumerals(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(
                when (ch) {
                    in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                    in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                    '٫' -> '.'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun hasWord(norm: String, word: String): Boolean {
        val tokens = norm.split(' ')
        return if (word.contains(' ')) {
            norm.contains(word)
        } else {
            tokens.any { it == word }
        }
    }

    private fun hasAnyWord(norm: String, words: List<String>): Boolean =
        words.any { hasWord(norm, it) }

    private fun matchesArabicKeywordToken(norm: String, keyword: String): Boolean {
        if (keyword.contains(' ')) return norm.contains(keyword)
        val tokens = norm.split(' ')
        return tokens.any { token ->
            token == keyword ||
                token == "ال$keyword" ||
                token == "و$keyword" ||
                token == "وال$keyword" ||
                token == "ب$keyword" ||
                token == "بال$keyword" ||
                token == "ل$keyword" ||
                token == "لل$keyword"
        }
    }

    private fun normalizeArabic(input: String): String {
        return input
            .lowercase(Locale("ar"))
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "") // strip diacritics
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        private val TX_NUMBER_REGEX = Regex("TX-[A-Za-z0-9\\-]+", RegexOption.IGNORE_CASE)
        private val AMOUNT_REGEX = Regex("(\\d+(?:\\.\\d{1,2})?)")
        private val COUNT_REGEX = Regex("\\b(\\d{1,2})\\b")
        private val DATE_REGEX = Regex("\\b(\\d{1,4}[/-]\\d{1,2}[/-]\\d{2,4})\\b")

        private val CONFIRM_WORDS = setOf("تاكيد", "نعم", "موافق", "اعتمد", "نفذ", "احفظ", "تمام", "ايوه")
        private val CANCEL_WORDS = setOf("الغاء", "لا", "تراجع", "ارفض", "الغي")
        private val QUERY_HINTS = listOf("اعرض", "عرض", "كم", "ما هو", "ما هي", "اجمالي", "مجموع", "وريني", "هات", "استعرض", "قائمه")
        private val CREATE_VERBS = listOf("سجل", "سجلي", "تسجيل", "اضف", "اضيف", "اضافه", "اكتب", "دون", "انشئ", "قيد", "صرفت", "دفعت", "اشتريت", "قبضت", "حصلت", "استلمت", "بعت")
        private val PAY_VERBS = listOf("سدد", "سددت", "سداد", "ادفع", "دفعت", "تصفيه", "صفيت", "تسويه", "سويت")
        private val DELETE_VERBS = listOf("احذف", "حذف", "امسح", "مسح", "ازاله", "الغاء")
        private val EDIT_VERBS = listOf("عدل", "تعديل", "غير", "تغيير", "تحديث")
        private val LIABILITY_KEYWORDS = listOf("التزام", "التزامات", "دين", "ديون", "ديوني", "قسط", "اقساط", "شيك", "شيكات", "كمبياله", "كمبيالات", "مديونيه", "قرض", "قروض")
        private val EXPENSE_KEYWORDS = listOf("مصروف", "مصاريف", "صرفت", "صرف", "دفعت", "اشتريت", "تكلفه", "سداد مورد", "خارج", "خارجين", "خارجه", "خرج", "خرجت", "طالع", "طالعين", "منصرف")
        private val INCOME_KEYWORDS = listOf("ايراد", "ايرادات", "تحصيل", "قبضت", "حصلت", "استلمت", "مبيعات", "توريد", "دفعه وارده", "داخل", "داخلين", "داخله", "دخل", "دخلت", "وارد", "وارده", "جاي", "جايين")
        private val ANALYTICAL_HINTS = listOf(
            "لماذا", "كيف", "حلل", "تحليل", "اقترح", "توصيه", "نصيحه", "ماذا لو",
            "قارن", "اولويه", "هامش", "تكلفه الوجبه", "وصفه", "مخزون", "مشروع",
            "شركه مقابل", "الشخصي", "ازاي", "إزاي", "ليه", "رتب", "خطه", "مخاطر",
            "تقييم", "قيم", "اشرح", "فهمني", "ساعدني", "رايك", "فكره", "زر"
        )
        private val QUESTION_STARTERS = listOf(
            "اين", "وين", "فين", "كيف", "ازاي", "لماذا", "ليه", "هل", "ممكن",
            "ماذا", "ايه", "وش", "احكيلي", "قولي", "فهمني", "اشرح", "ساعدني", "قيم", "زر"
        )
    }
}
