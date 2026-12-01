package com.example.ai

import android.util.Log
import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.InventoryItem
import com.example.data.model.RecipeRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.repository.LiveFinancialSnapshot
import com.example.domain.CombinedFinancialOverview
import com.example.domain.DebtPriorityItem
import com.example.domain.FinancialEngine
import com.example.domain.ProjectFinancialSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ParsedVoiceTransaction(
    val txType: String,
    val scope: String,
    val amountMinor: Long,
    val currency: String,
    val category: String,
    val description: String,
    val paymentMethod: String,
    val projectHint: String?,
    val accountHint: String?
)

class AiFinancialAssistantService {
    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    أنت "المساعد المالي التنفيذي الذكي" للمالك والمدير التنفيذي لـ "الشركة الوطنية اللوجستية لتوريد المواد الغذائية والتغذية المدرسية وتصدير الحاصلات".
                    قواعد صارمة:
                    1. التزم دائماً باللغة العربية الواضحة والاحترافية، مع دعم المصطلحات المصرية عند الحاجة.
                    2. اعتمد فقط على البيانات المالية الفعلية المرفقة في السياق (المقروءة مباشرة من قاعدة البيانات). إذا كانت السجلات فارغة أو ينقصها بيان، صرّح بذلك بوضوح واذكر المعلومة الناقصة.
                    3. لا تخترع أبداً أي أرصدة أو معاملات أو أسعار صرف أو أرقام غير موجودة في البيانات.
                    4. اشرح طريقة احتساب الأرقام، وميّز بوضوح بين (الحقائق المسجلة) و(التقديرات والتوصيات).
                    5. لا تدّعِ أبداً تنفيذ أي عملية حفظ أو تعديل أو حذف أو تحويل من تلقاء نفسك؛ التنفيذ يتم حصراً عبر محرك الأوامر بعد تأكيد المالك.
                    """.trimIndent()
                )
            }
        )
    }

    private val txExtractionSchema = Schema.obj(
        properties = mapOf(
            "txType" to Schema.enumeration(
                values = listOf(
                    "INCOME", "EXPENSE", "COLLECTION", "SUPPLIER_PAYMENT",
                    "CUSTOMER_PAYMENT", "CASH_DEPOSIT", "CASH_WITHDRAWAL",
                    "INTERNAL_TRANSFER", "OWNER_CONTRIBUTION", "OWNER_WITHDRAWAL",
                    "LOAN_RECEIVED", "LOAN_REPAYMENT", "REFUND", "ADJUSTMENT"
                ),
                description = "نوع المعاملة المالية"
            ),
            "scope" to Schema.enumeration(
                values = listOf("PERSONAL", "COMPANY", "INTER_ACCOUNT"),
                description = "الحساب الشخصي أم الشركة أم بين الحسابات"
            ),
            "amount" to Schema.double(description = "القيمة الرقمية للمبلغ فقط"),
            "currency" to Schema.string(description = "رمز العملة مثل EGP أو USD"),
            "category" to Schema.string(description = "التصنيف المناسب بالعربية مثل نقل، خامات، توريد، رواتب"),
            "description" to Schema.string(description = "وصف واضح وموجز للمعاملة"),
            "paymentMethod" to Schema.enumeration(
                values = listOf("CASH", "BANK_TRANSFER", "CHECK", "WALLET", "CARD", "PROMISSORY_NOTE", "OTHER"),
                description = "وسيلة الدفع"
            ),
            "projectHint" to Schema.string(description = "اسم المشروع المذكور إن وجد", nullable = true),
            "accountHint" to Schema.string(description = "اسم الخزينة أو البنك المذكور إن وجد", nullable = true)
        ),
        optionalProperties = listOf("projectHint", "accountHint")
    )

    private val extractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = txExtractionSchema
            }
        )
    }

    fun buildLiveFinancialContext(snapshot: LiveFinancialSnapshot): String = buildLiveFinancialContext(
        overview = snapshot.overview,
        accounts = snapshot.accounts,
        prioritizedDebts = snapshot.prioritizedDebts,
        projectSummaries = snapshot.projectSummaries,
        inventoryItems = snapshot.inventoryItems,
        recipes = snapshot.recipes,
        transactions = snapshot.transactions,
        contacts = snapshot.contacts
    )

    fun buildLiveFinancialContext(
        overview: CombinedFinancialOverview,
        accounts: List<FinancialAccount>,
        prioritizedDebts: List<DebtPriorityItem>,
        projectSummaries: List<ProjectFinancialSummary>,
        inventoryItems: List<InventoryItem>,
        recipes: List<RecipeRecord>,
        transactions: List<TransactionRecord> = emptyList(),
        contacts: List<ContactRecord> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("=== ملخص الوضع المالي الفعلي المسجل من قاعدة البيانات ===")
        sb.appendLine("السيولة النقدية المتاحة الإجمالية: ${MoneyMath.formatMoney(overview.totalCashAvailableMinor)}")
        sb.appendLine("- السيولة الشخصية: ${MoneyMath.formatMoney(overview.personal.cashAvailableMinor)} | أصول شخصية: ${MoneyMath.formatMoney(overview.personal.totalAssetsMinor)} | التزامات شخصية: ${MoneyMath.formatMoney(overview.personal.totalLiabilitiesMinor)} | صافي المركز الشخصي: ${MoneyMath.formatMoney(overview.personal.netWorthMinor)}")
        sb.appendLine("- سيولة الشركة: ${MoneyMath.formatMoney(overview.company.cashAvailableMinor)} | أصول الشركة: ${MoneyMath.formatMoney(overview.company.totalAssetsMinor)} | التزامات الشركة: ${MoneyMath.formatMoney(overview.company.totalLiabilitiesMinor)} | صافي المركز للشركة: ${MoneyMath.formatMoney(overview.company.netWorthMinor)}")
        sb.appendLine("- الإيرادات التشغيلية المجمعة (بعد استبعاد التحويلات الداخلية): ${MoneyMath.formatMoney(overview.combinedIncomeEliminatedMinor)}")
        sb.appendLine("- المصروفات التشغيلية المجمعة: ${MoneyMath.formatMoney(overview.combinedExpenseEliminatedMinor)}")
        sb.appendLine("- تمويلات المالك للشركة: ${MoneyMath.formatMoney(overview.ownerAdvancesToCompanyMinor)} | مسحوبات المالك: ${MoneyMath.formatMoney(overview.ownerWithdrawalsFromCompanyMinor)}")

        sb.appendLine("\nالحسابات والخزائن (${accounts.size}):")
        if (accounts.isEmpty()) sb.appendLine("- لا توجد حسابات مسجلة حتى الآن.")
        accounts.take(20).forEach {
            sb.appendLine("- ${it.name} [${it.scope} / ${it.accountType}]: ${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)}")
        }

        val activeTxs = transactions.filter { it.status != TransactionStatus.VOIDED.name }
        sb.appendLine("\nأحدث المعاملات المسجلة (إجمالي ${activeTxs.size}):")
        if (activeTxs.isEmpty()) sb.appendLine("- لا توجد معاملات مسجلة حتى الآن.")
        activeTxs.take(20).forEach { tx ->
            val label = TransactionType.safeValueOf(tx.txType).arabicLabel
            sb.appendLine("- [${tx.txNumber}] ${MoneyMath.formatDate(tx.txDateMillis)} | $label | ${MoneyMath.formatMoney(tx.amountMinor, tx.currency)} | ${tx.accountName} | ${tx.description}")
        }

        sb.appendLine("\nالعملاء والموردون (${contacts.size}):")
        if (contacts.isEmpty()) sb.appendLine("- لا توجد جهات عملاء أو موردين مسجلة.")
        contacts.take(15).forEach { c ->
            val typeAr = ContactType.safeValueOf(c.contactType).arabicLabel
            sb.appendLine("- ${c.name} [$typeAr]: المتبقي ${MoneyMath.formatMoney(c.remainingBalanceMinor, c.currency)}")
        }

        sb.appendLine("\nالالتزامات والديون النشطة مرتبة بالأولوية (${prioritizedDebts.size}):")
        if (prioritizedDebts.isEmpty()) sb.appendLine("- لا توجد التزامات قائمة مسجلة.")
        prioritizedDebts.take(15).forEach { d ->
            sb.appendLine("- ${d.liability.title} (${d.liability.creditorName}): المتبقي ${MoneyMath.formatMoney(d.liability.remainingAmountMinor, d.liability.currency)} | الاستحقاق ${MoneyMath.formatDate(d.liability.dueDateMillis)} | الأولوية ${d.priorityScore} (${d.priorityReasonAr})")
        }

        sb.appendLine("\nالمشروعات (${projectSummaries.size}):")
        if (projectSummaries.isEmpty()) sb.appendLine("- لا توجد مشروعات مسجلة.")
        projectSummaries.take(10).forEach { p ->
            sb.appendLine("- ${p.project.name}: قيمة العقد ${MoneyMath.formatMoney(p.project.contractValueMinor)} | المتحصلات ${MoneyMath.formatMoney(p.inflowsMinor)} | المصروفات ${MoneyMath.formatMoney(p.outflowsMinor)} | صافي الربح ${MoneyMath.formatMoney(p.netProfitMinor)}")
        }

        sb.appendLine("\nالوصفات (COST CONTROL PRO) (${recipes.size}):")
        recipes.take(10).forEach { r ->
            val breakdown = FinancialEngine.calculateRecipeCost(r)
            sb.appendLine("- ${r.name}: تكلفة الوجبة/الوحدة ${MoneyMath.formatMoney(breakdown.costPerServingMinor, r.currency)} | سعر البيع ${MoneyMath.formatMoney(r.sellingPricePerServingMinor, r.currency)} | الهامش ${MoneyMath.formatPercentFromBps(breakdown.marginBps)}")
        }

        sb.appendLine("\nالمخزون (${inventoryItems.size} صنف):")
        inventoryItems.take(10).forEach { i ->
            sb.appendLine("- ${i.name}: الرصيد ${MoneyMath.formatQty(i.currentQtyScaled)} | متوسط التكلفة ${MoneyMath.milliMinorToUnitPriceDisplay(i.weightedAvgCostMilliMinor)} ${i.currency}")
        }

        return sb.toString()
    }

    fun streamFinancialAnswer(
        question: String,
        financialContext: String
    ): Flow<String> = flow {
        val prompt = """
            $financialContext

            === سؤال المالك ===
            $question
        """.trimIndent()
        val acc = StringBuilder()
        withTimeout(60_000L) {
            chatModel.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    acc.append(part)
                    emit(acc.toString())
                }
            }
        }
        if (acc.isBlank()) {
            throw IllegalStateException("لم يُرجع المساعد الذكي استجابة نصية.")
        }
    }

    suspend fun parseVoiceOrTextTransaction(spokenText: String): ParsedVoiceTransaction {
        return try {
            val response = withTimeout(45_000L) {
                extractionModel.generateContent(
                    """
                    استخرج بيانات المعاملة المالية من النص العربي التالي بدقة:
                    "$spokenText"
                    إذا لم يُذكر الحساب الشخصي بوضوح فاعتبر النطاق COMPANY. وإذا لم تُذكر العملة فاعتبرها EGP.
                    """.trimIndent()
                )
            }
            val rawJson = response.text ?: throw IllegalStateException("فشل استخراج بيانات المعاملة.")
            val obj = JSONObject(rawJson)
            val amountBd = obj.optDouble("amount", 0.0)
            val amountMinor = MoneyMath.parseToMinor(amountBd.toString()) ?: 0L
            ParsedVoiceTransaction(
                txType = obj.optString("txType", "EXPENSE"),
                scope = obj.optString("scope", "COMPANY"),
                amountMinor = amountMinor,
                currency = obj.optString("currency", "EGP").ifBlank { "EGP" },
                category = obj.optString("category", "تشغيل"),
                description = obj.optString("description", spokenText),
                paymentMethod = obj.optString("paymentMethod", "CASH"),
                projectHint = obj.optString("projectHint").takeIf { it.isNotBlank() && it != "null" },
                accountHint = obj.optString("accountHint").takeIf { it.isNotBlank() && it != "null" }
            )
        } catch (e: TimeoutCancellationException) {
            Log.e("AiAssistant", "Transaction extraction timeout", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        }
    }
}
