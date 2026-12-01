package com.example.ai

import com.example.core.MoneyMath
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.PaymentMethod
import com.example.data.model.ProjectRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.repository.LiveFinancialSnapshot
import com.example.domain.FinancialEngine
import java.text.SimpleDateFormat
import java.util.Calendar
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
}

sealed interface AssistantExecutionOutcome {
    data class Reply(
        val text: String,
        val pendingAction: PendingAssistantAction? = null,
        val actionSucceeded: Boolean = false
    ) : AssistantExecutionOutcome

    data class NeedsGeminiStream(
        val question: String,
        val context: String
    ) : AssistantExecutionOutcome

    data class Unauthorized(val message: String) : AssistantExecutionOutcome
    data class Error(val message: String) : AssistantExecutionOutcome
}

enum class ParsedIntentKind {
    CONFIRM_PENDING,
    CANCEL_PENDING,
    QUERY_TREASURY_BALANCE,
    QUERY_INCOME_EXPENSE_TOTALS,
    QUERY_RECENT_TRANSACTIONS,
    QUERY_CONTACTS,
    GENERATE_PERIOD_REPORT,
    PREPARE_CREATE_TX,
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
    val clarificationReason: String? = null
)

class AssistantCommandEngine(
    private val repository: FinancialRepository,
    private val aiService: AiFinancialAssistantService = AiFinancialAssistantService()
) {
    suspend fun processPrompt(
        prompt: String,
        pendingAction: PendingAssistantAction?,
        isOnline: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): AssistantExecutionOutcome {
        val authorizedUid = repository.authorizedUserIdOrNull()
            ?: return AssistantExecutionOutcome.Unauthorized(
                "غير مصرح: يرجى تسجيل الدخول بحساب المالك المعتمد قبل تنفيذ أي استعلام أو عملية مالية."
            )

        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return AssistantExecutionOutcome.Reply("يرجى كتابة أو نطق الأمر المالي المطلوب تنفيذه.")
        }

        val parsed = parseCommand(trimmed, hasPendingAction = pendingAction != null, nowMillis = nowMillis)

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

            ParsedIntentKind.PREPARE_EDIT_TX -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareEditTransaction(parsed, snapshot)
            }

            ParsedIntentKind.PREPARE_DELETE_TX -> {
                val snapshot = repository.loadLiveSnapshot()
                prepareDeleteTransaction(parsed, snapshot)
            }

            ParsedIntentKind.UNKNOWN_NEEDS_CLARIFICATION -> {
                AssistantExecutionOutcome.Reply(
                    parsed.clarificationReason
                        ?: "لم أفهم المطلوب بدقة. يمكنك أن تطلب مثلاً:\n• اعرض رصيد الخزينة\n• اعرض آخر 5 معاملات\n• اعرض إجمالي الإيرادات والمصروفات\n• سجّل مصروف 500 جنيه نقل بضاعة\n• استخرج تقريراً مالياً لهذا الشهر"
                )
            }

            ParsedIntentKind.ANALYTICAL_OR_OPEN -> {
                val snapshot = repository.loadLiveSnapshot()
                if (!isOnline) {
                    AssistantExecutionOutcome.Reply(
                        "التحليل الحواري الذكي يتطلب اتصالاً بالإنترنت.\nيمكنك استخدام الأوامر المباشرة دون إنترنت مثل: «اعرض رصيد الخزينة»، «اعرض آخر 5 معاملات»، «سجّل مصروف 100 جنيه...»، و«استخرج تقريراً مالياً لهذا الشهر»."
                    )
                } else {
                    val context = aiService.buildLiveFinancialContext(snapshot)
                    AssistantExecutionOutcome.NeedsGeminiStream(question = trimmed, context = context)
                }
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

            is PendingAssistantAction.EditTransaction -> {
                val updateRes = repository.updateTransactionSafely(pending.updated)
                updateRes.fold(
                    onSuccess = { persisted ->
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
        }
    }

    private fun prepareCreateTransaction(
        parsed: ParsedAssistantCommand,
        snapshot: LiveFinancialSnapshot
    ): AssistantExecutionOutcome {
        val activeAccounts = snapshot.accounts.filter { !it.archived }
        if (activeAccounts.isEmpty()) {
            return AssistantExecutionOutcome.Reply(
                "لا يمكن تسجيل معاملة لأن قاعدة البيانات لا تحتوي على أي خزينة أو حساب بنكي بعد. يرجى إضافة حساب أولاً من قسم «الخزينة والبنوك»."
            )
        }

        val amountMinor = parsed.amountMinor
        if (amountMinor == null || amountMinor <= 0L) {
            return AssistantExecutionOutcome.Reply(
                "يرجى تحديد قيمة المبلغ بشكل واضح لتسجيل العملية (مثال: «سجّل مصروف 250 جنيه نقل بضاعة»)."
            )
        }

        val targetScope = parsed.scope ?: TxScope.COMPANY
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
        hasPendingAction: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedAssistantCommand {
        val arabicNormalizedNumbers = normalizeNumerals(rawText.trim())
        val norm = normalizeArabic(arabicNormalizedNumbers)

        if (hasPendingAction) {
            if (norm in CONFIRM_WORDS || norm.startsWith("اكد") || norm.startsWith("تاكيد") || norm.startsWith("نعم") || norm.startsWith("موافق") || norm.startsWith("نفذ")) {
                return ParsedAssistantCommand(ParsedIntentKind.CONFIRM_PENDING, rawText, norm)
            }
            if (norm in CANCEL_WORDS || norm.startsWith("الغ") || norm.startsWith("تراجع") || norm.startsWith("ارفض")) {
                return ParsedAssistantCommand(ParsedIntentKind.CANCEL_PENDING, rawText, norm)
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

        // Delete Transaction
        if (DELETE_VERBS.any { hasWord(norm, it) } &&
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
        if (EDIT_VERBS.any { hasWord(norm, it) } &&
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

        // Report extraction
        if (!hasExplicitRecordVerb &&
            (norm.contains("تقرير") || norm.contains("كشف مالي") || (norm.contains("ملخص") && (norm.contains("فتره") || norm.contains("شهر") || norm.contains("اسبوع") || norm.contains("يوم") || norm.contains("سنه") || norm.contains("مالي"))))
        ) {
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
        if ((mentionsCustomers || mentionsSuppliers || mentionsContacts) && !hasExplicitRecordVerb) {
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

        // Revenue & Expense totals query
        val isQuery = !hasExplicitRecordVerb && (hasAnyWord(norm, QUERY_HINTS) || !CREATE_VERBS.any { hasWord(norm, it) })
        if (isQuery && (norm.contains("ايرادات") || norm.contains("مصروفات") || norm.contains("مصاريف") || norm.contains("ارباح") || norm.contains("صافي الربح"))) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_INCOME_EXPENSE_TOTALS,
                rawText = rawText,
                normalizedText = norm
            )
        }

        // Treasury balance query
        if (isQuery && (norm.contains("رصيد") || norm.contains("خزينه") || norm.contains("خزنه") || norm.contains("سيوله") || norm.contains("معايا كام") || norm.contains("فلوس"))) {
            return ParsedAssistantCommand(
                kind = ParsedIntentKind.QUERY_TREASURY_BALANCE,
                rawText = rawText,
                normalizedText = norm
            )
        }

        // Create Expense / Income transaction
        val isExpenseIntent = EXPENSE_KEYWORDS.any { norm.contains(it) }
        val isIncomeIntent = INCOME_KEYWORDS.any { norm.contains(it) }

        if (hasExplicitRecordVerb || isExpenseIntent || isIncomeIntent) {
            val extractedAmount = extractAmountMinor(textWithoutTxNumber)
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
                        clarificationReason = "لتسجيل ${txType.arabicLabel}، يرجى تحديد المبلغ بالأرقام مع الوصف (مثال: «سجّل ${txType.arabicLabel} بقيمة 500 جنيه»)."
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
                return ParsedAssistantCommand(
                    kind = ParsedIntentKind.PREPARE_CREATE_TX,
                    rawText = rawText,
                    normalizedText = norm,
                    txType = txType,
                    scope = scope,
                    amountMinor = extractedAmount,
                    accountHint = accountHint,
                    description = cleanDesc.ifBlank { "${txType.arabicLabel}: $rawText" },
                    category = category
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

    private fun extractAmountMinor(text: String): Long? {
        val cleaned = text.replace(",", "").replace("٬", "")
        val match = AMOUNT_REGEX.find(cleaned)?.groupValues?.getOrNull(1) ?: return null
        return MoneyMath.parseToMinor(match)
    }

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
            .replace(Regex("^(?:من فضلك|لو سمحت|سجل|سجّل|اضف|أضف|اكتب|دون|دوّن)\\s*"), "")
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
        private val CREATE_VERBS = listOf("سجل", "اضف", "اكتب", "دون", "انشئ", "صرفت", "دفعت", "اشتريت", "سددت", "قبضت", "حصلت", "استلمت", "بعت")
        private val DELETE_VERBS = listOf("احذف", "حذف", "امسح", "مسح", "ازاله", "الغاء")
        private val EDIT_VERBS = listOf("عدل", "تعديل", "غير", "تغيير", "تحديث")
        private val EXPENSE_KEYWORDS = listOf("مصروف", "مصاريف", "صرفت", "صرف", "دفعت", "اشتريت", "تكلفه", "سداد مورد")
        private val INCOME_KEYWORDS = listOf("ايراد", "ايرادات", "تحصيل", "قبضت", "حصلت", "استلمت", "مبيعات", "توريد", "دفعه وارده")
        private val ANALYTICAL_HINTS = listOf("لماذا", "كيف", "حلل", "تحليل", "اقترح", "توصيه", "نصيحه", "ماذا لو", "قارن", "ديون", "اولويه", "هامش", "تكلفه الوجبه", "وصفه", "مخزون", "مشروع", "شركه مقابل", "الشخصي")
    }
}
