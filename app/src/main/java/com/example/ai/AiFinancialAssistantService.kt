package com.example.ai

import android.content.Context
import android.util.Log
import com.example.core.MoneyMath
import com.example.core.isFirebaseInitialized
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.InventoryItem
import com.example.data.model.PoEventRecord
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
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val AI_TAG = "AiFinancialAssistant"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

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

data class AiConversationTurn(
    val fromUser: Boolean,
    val text: String
)

enum class AiInteractiveIntentType {
    CHAT_OR_ANALYSIS,
    CREATE_TRANSACTION,
    CREATE_LIABILITY,
    PAY_LIABILITY,
    EDIT_TRANSACTION,
    DELETE_TRANSACTION
}

data class AiInteractiveIntentResult(
    val intentType: AiInteractiveIntentType,
    val txType: String = "EXPENSE",
    val scope: String = "COMPANY",
    val amountMinor: Long? = null,
    val currency: String = "EGP",
    val category: String = "",
    val description: String = "",
    val creditorName: String = "",
    val liabilityCategory: String = "COMPANY_DEBT",
    val paymentMethod: String = "CASH",
    val accountHint: String? = null,
    val projectHint: String? = null,
    val targetTxNumber: String? = null,
    val useLatestTx: Boolean = false,
    val assistantMessage: String = ""
)

data class PoEventAiFilterOutcome(
    val summary: String,
    val alerts: String?,
    val needsModification: Boolean
)

open class AiFinancialAssistantService(
    private val appContext: Context? = null
) {
    private fun ensureFirebaseReady(): Boolean = runCatching {
        val ctx = appContext?.applicationContext
        if (ctx != null) {
            isFirebaseInitialized(ctx)
        } else {
            FirebaseApp.getInstance()
            true
        }
    }.getOrDefault(false)

    open fun isCloudAiAvailable(): Boolean = ensureFirebaseReady()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun chatSystemInstructionContent(): Content = content {
        text(
            """
            أنت "المدير المالي التنفيذي الذكي" (مدعوم بنموذج Gemini) للمؤسس والرئيس التنفيذي لـ "الشركة الوطنية اللوجستية لتوريد المواد الغذائية والتغذية المدرسية وتصدير الحاصلات".
            أنت مساعد ذكاء اصطناعي طبيعي وتفاعلي بالكامل مثل Gemini: تفهم العربية الفصحى واللهجة المصرية والإنجليزية، وتتحاور بمرونة وذكاء عبر المحادثة المتصلة وتجيب عن الأسئلة المالية والإدارية والتشغيلية وأسئلة استخدام التطبيق.

            خريطة أزرار وشاشات التطبيق لمساعدة المالك عند أي سؤال عن أماكن الأزرار أو طريقة العمل:
            - شاشة المساعد الذكي (الشاشة الحالية):
              • زر مشبك الورق (📎) يسار حقل الكتابة (وكذلك البطاقة الذهبية «اضغط هنا لرفع أو سحب أي ملف تقرير»): لرفع وتحليل أي ملف PDF أو Excel أو Word أو صورة أو نص فوراً، واستخراج البنود وحساب (ليا / عليا / واخد) ثم حفظه في كشوف التسوية أو ترحيله لحساب.
              • زر الميكروفون (🎙️): للإملاء الصوتي المباشر بالعربية لتسجيل المعاملات أو طرح الأسئلة.
              • زر الإرسال (السهم): لإرسال الرسالة أو تحليل الملف المرفق.
              • أزرار الشريط العلوي للمساعد: زر السماعة لتفعيل/إيقاف النطق الصوتي، وزر المسح لمسح المحادثة.
              • بطاقات التنفيذ السريع واختصارات المتابعة أعلى حقل الإدخال.
            - الشريط السفلي للتطبيق:
              • الرئيسية: الملخص السريع، المايك الذكي، ورفع ملف تقرير سريع.
              • المعاملات: سجل الحركات اليومية والبحث والفلاتر وإضافة معاملة.
              • الالتزامات: الديون والأقساط والشيكات وخطة الأولويات والسداد.
              • التكاليف (Cost Control Pro): وصفات الوجبات والإنتاج والهالك وعقود الإعاشة والتصدير.
              • الأقسام: أموالي الشخصية، الشركة اللوجستية، الخزينة والبنوك، العملاء والموردون، المشروعات والعقود، التقارير المالية (وتحتها قسم «تسوية وطباعة كشف لنا وعلينا» وتصدير PDF/Excel)، التنبيهات المالية، أوامر الشراء والفعاليات (PO & Events Hub)، الإعدادات والمزامنة، ومعالج الجرد.

            قواعد الدقة المحاسبية الصارمة:
            1. تحاور بشكل طبيعي ومفيد ومباشر — لا تكرر قوالب محفوظة، وأجب عن سؤال المالك تحديداً.
            2. عند ذكر أرصدة أو معاملات أو ديون خاصة بالمستخدم، اعتمد حصراً على "ملخص الوضع المالي الفعلي" المرفق في الرسالة (المقروء من قاعدة البيانات). لا تخترع أرقاماً أو معاملات غير موجودة.
            3. إذا كانت قاعدة البيانات فارغة (0.00 ج.م)، وضّح ذلك بلطف وساعد المالك في خطوته التالية (مثل إرفاق كشف PDF عبر زر 📎 أو تسجيل أول معاملة).
            4. ميّز بوضوح بين (الحقائق المسجلة) و(التوصيات أو التقديرات الاستشارية).
            5. لا تدّعِ تنفيذ حفظ أو تعديل أو حذف مالي مباشرة؛ أوامر القيد والتعديل تمر عبر بطاقة تأكيد صريحة يعتمدها المالك.
            """.trimIndent()
        )
    }

    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chatSystemInstructionContent()
        )

    private val primaryChatModel by lazy {
        buildChatModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        buildChatModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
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

    private fun buildTxExtractionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = txExtractionSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryExtractionModel by lazy {
        buildTxExtractionModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackExtractionModel by lazy {
        buildTxExtractionModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val interactiveIntentSchema = Schema.obj(
        properties = mapOf(
            "intentType" to Schema.enumeration(
                values = listOf(
                    "CHAT_OR_ANALYSIS",
                    "CREATE_TRANSACTION",
                    "CREATE_LIABILITY",
                    "PAY_LIABILITY",
                    "EDIT_TRANSACTION",
                    "DELETE_TRANSACTION"
                ),
                description = "نية المستخدم من الرسالة مع مراعاة سياق المحادثة"
            ),
            "txType" to Schema.enumeration(
                values = listOf(
                    "INCOME", "EXPENSE", "COLLECTION", "SUPPLIER_PAYMENT",
                    "CUSTOMER_PAYMENT", "CASH_DEPOSIT", "CASH_WITHDRAWAL",
                    "INTERNAL_TRANSFER", "OWNER_CONTRIBUTION", "OWNER_WITHDRAWAL",
                    "LOAN_RECEIVED", "LOAN_REPAYMENT", "REFUND", "ADJUSTMENT"
                ),
                description = "نوع المعاملة إذا كانت نية إنشاء معاملة",
                nullable = true
            ),
            "scope" to Schema.enumeration(
                values = listOf("COMPANY", "PERSONAL"),
                description = "حسابات الشركة أم الحساب الشخصي",
                nullable = true
            ),
            "amount" to Schema.double(description = "المبلغ الرقمي المستخرج إن وجد، وإلا null", nullable = true),
            "currency" to Schema.string(description = "العملة مثل EGP أو USD أو SAR", nullable = true),
            "category" to Schema.string(description = "التصنيف بالعربية", nullable = true),
            "description" to Schema.string(description = "البيان أو الوصف المستخرج", nullable = true),
            "creditorName" to Schema.string(description = "اسم الدائن أو المستفيد أو المورد إن وجد", nullable = true),
            "liabilityCategory" to Schema.enumeration(
                values = listOf(
                    "COMPANY_DEBT", "PERSONAL_DEBT", "SUPPLIER_BALANCE",
                    "OUTSTANDING_CHECK", "PROMISSORY_NOTE", "BANK_LOAN",
                    "INSTALLMENT", "RENT", "SALARIES", "TAXES_GOV"
                ),
                description = "فئة الالتزام المالي إن كان CREATE_LIABILITY",
                nullable = true
            ),
            "paymentMethod" to Schema.enumeration(
                values = listOf("CASH", "BANK_TRANSFER", "CHECK", "WALLET", "CARD", "PROMISSORY_NOTE", "OTHER"),
                description = "وسيلة الدفع",
                nullable = true
            ),
            "accountHint" to Schema.string(description = "اسم أو نوع الحساب المذكور مثل بنك أو خزينة أو محفظة", nullable = true),
            "projectHint" to Schema.string(description = "اسم المشروع المذكور إن وجد", nullable = true),
            "targetTxNumber" to Schema.string(description = "رقم القيد مثل TX-0001 إن ذُكر", nullable = true),
            "useLatestTx" to Schema.boolean(description = "هل يشير المستخدم إلى آخر معاملة؟", nullable = true),
            "assistantMessage" to Schema.string(description = "رد تفاعلي موجز ومساعد بالعربية إذا كان هناك بيان ناقص أو ملاحظة تمهيدية")
        ),
        optionalProperties = listOf(
            "txType", "scope", "amount", "currency", "category", "description",
            "creditorName", "liabilityCategory", "paymentMethod", "accountHint",
            "projectHint", "targetTxNumber", "useLatestTx"
        )
    )

    // Fast latency-sensitive intent classifier: gemini-3.5-flash-lite with ThinkingLevel.MINIMAL
    private val fastInteractiveRoutingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = interactiveIntentSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val reportAnalysisSchema = Schema.obj(
        properties = mapOf(
            "executiveSummaryAr" to Schema.string(
                description = "ملخص تحليلي دقيق بالعربية يوضح الموقف المالي للمالك من التقرير (ليا / عليا / واخد / صافي الموقف)"
            ),
            "ownerNamesDetected" to Schema.array(
                items = Schema.string(description = "اسم أو صفة المالك في التقرير مثل أنا أو الشركة"),
                description = "أسماء المالك أو كياناته المكتشفة داخل التقرير"
            ),
            "entries" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "fromParty" to Schema.string(description = "الطرف الدافع أو المُعطي"),
                        "toParty" to Schema.string(description = "الطرف المستلم أو الآخذ"),
                        "description" to Schema.string(description = "نص البند أو الوصف كما ورد بالتقرير"),
                        "amount" to Schema.double(description = "القيمة الرقمية للمبلغ كما وردت دون اختراع"),
                        "currency" to Schema.string(description = "رمز العملة مثل EGP أو USD أو SAR"),
                        "ownerRelation" to Schema.enumeration(
                            values = listOf("FOR_ME", "ON_ME", "TAKEN", "THIRD_PARTY"),
                            description = "موقف المالك: FOR_ME (لي عند الغير)، ON_ME (عليّ للغير)، TAKEN (مقبوض/واخد)، THIRD_PARTY (بين أطراف أخرى)"
                        ),
                        "suggestedScope" to Schema.enumeration(
                            values = listOf("COMPANY", "PERSONAL"),
                            description = "النطاق المقترح COMPANY للشركة أو PERSONAL للشخصي"
                        ),
                        "suggestedTxType" to Schema.enumeration(
                            values = listOf(
                                "INCOME", "EXPENSE", "COLLECTION", "SUPPLIER_PAYMENT",
                                "CUSTOMER_PAYMENT", "INTERNAL_TRANSFER", "LOAN_RECEIVED", "LOAN_REPAYMENT"
                            ),
                            description = "نوع القيد المقترح إن أراد المالك ترحيله"
                        ),
                        "dateHint" to Schema.string(description = "التاريخ المذكور بالبند إن وجد", nullable = true),
                        "notes" to Schema.string(description = "ملاحظة توضيحية قصيرة", nullable = true)
                    ),
                    optionalProperties = listOf("dateHint", "notes")
                ),
                description = "قائمة جميع البنود المالية المستخرجة من التقرير"
            ),
            "missingOrUnclearLines" to Schema.array(
                items = Schema.string(description = "أي سطر غامض أو ينقصه مبلغ أو طرف واضح"),
                description = "أسطر غير مكتملة أو تحتاج توضيحاً من المالك"
            )
        )
    )

    private fun reportAnalysisSystemInstructionContent(): Content = content {
        text(
            """
            أنت محلل تقارير ومراجعات مالية محترف للمالك والمدير التنفيذي.
            مهمتك قراءة أي ملف أو تقرير بأي صيغة أو أسلوب كتابة (مثل: "فلان ادى فلان كذا"، جداول، كشوف عمولات ومسحوبات، رسائل، فواتير، صور أو PDF).
            قواعد صارمة جداً للدقة المحاسبية:
            1. استخرج البنود التفصيلية الفعلية فقط دون اختراع أرقام ودون تكرار الجمع أبداً:
               - تجاهل فقرات "الملخص التنفيذي" وصفوف "الإجمالي / المجموع / صافي الحساب / الخلاصة والفرق" و"التوصيات المحاسبية / اعتماد الإدارة" حتى لا يتكرر احتساب المبالغ مرتين.
               - إذا احتوى التقرير على قسم "كشف العمولات المستحقة / المستحقات لنا"، صنّف كل بند فردي تحته كـ FOR_ME.
               - إذا احتوى على قسم "كشف المسحوبات والسلف والمصروفات المخصومة"، صنّف كل بند فردي تحته كـ ON_ME، والتقط القيمة النهائية الفعلية للبند (وليس أرقاماً توضيحية داخل الأقواس مثل "من أصل عهدة 20,000").
               - إذا ذكر التقرير قسماً بعنوان "حساب مستقل" أو نصّ صراحةً على "استبعاد هذا المبلغ من كشف المسحوبات أعلاه" (مثل حساب عمولة الكانتين الألمانية المستقل 5,000 ج.م)، فلا تُدرجه ضمن خصومات ON_ME في التسوية الحالية ولا تجمع قيمته في الإجماليات، بل اذكره بوضوح في executiveSummaryAr وأضفه في missingOrUnclearLines مسبوقاً بعبارة "حساب مستقل (مستبعد من الخصم): ...".
            2. حدد موقف المالك لكل بند بدقة:
               - FOR_ME: مال للمالك عند غيره (لي / مستحق لي / عمولة مستحقة).
               - ON_ME: مسحوبات أو سلف أو التزام مخصوم على المالك (عليّ / مخصوم).
               - TAKEN: مبلغ قبضه أو استلمه المالك بالفعل (واخد / قبضت / استلمت).
               - THIRD_PARTY: حركة بين طرفين آخرين غير المالك مباشرة.
            3. أضف أي سطر يفتقد رقماً أو غير واضح داخل missingOrUnclearLines ولا تخمّن رقمه.
            """.trimIndent()
        )
    }

    private fun buildReportAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reportAnalysisSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = reportAnalysisSystemInstructionContent()
        )

    private val primaryReportAnalysisModel by lazy {
        buildReportAnalysisModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackReportAnalysisModel by lazy {
        buildReportAnalysisModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val poFilterSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "ملخص مفلتر واضح للمدير المالي"),
            "alerts" to Schema.string(description = "تنبيهات أو ملاحظات إن وجدت"),
            "decision" to Schema.enumeration(
                values = listOf("APPROVED", "NEEDS_MODIFICATION"),
                description = "القرار المقترح"
            )
        )
    )

    private fun buildPoFilterModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = poFilterSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPoFilterModel by lazy {
        buildPoFilterModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackPoFilterModel by lazy {
        buildPoFilterModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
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

    open fun streamFinancialAnswer(
        question: String,
        financialContext: String,
        history: List<AiConversationTurn> = emptyList()
    ): Flow<String> = flow {
        if (!ensureFirebaseReady()) {
            emit(
                buildString {
                    appendLine("الوضع المحلي يعمل الآن لتعذر تهيئة خدمة Gemini السحابية على هذا الجهاز.")
                    appendLine("الأوامر المباشرة (تسجيل معاملة، التزام، تقرير، أو استيراد ملف نصي/CSV/Excel) تعمل محلياً بدون إنترنت.")
                }.trim()
            )
            return@flow
        }

        val chatHistory: List<Content> = history
            .filter { it.text.isNotBlank() }
            .takeLast(14)
            .map { turn ->
                content(role = if (turn.fromUser) "user" else "model") {
                    text(turn.text)
                }
            }

        val prompt = """
            $financialContext

            === رسالة المالك الحالية ===
            $question
        """.trimIndent()

        val fullText = try {
            runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val acc = StringBuilder()
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(prompt).collect { chunk ->
                    val part = chunk.text.orEmpty()
                    if (part.isNotEmpty()) {
                        acc.append(part)
                        emit(acc.toString())
                    }
                }
                acc.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Gemini streaming chat failed", e)
            throw e
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج Gemini استجابة نصية.")
        }
    }

    open suspend fun analyzeConversationalCommand(
        userPrompt: String,
        history: List<AiConversationTurn>,
        financialContext: String
    ): AiInteractiveIntentResult {
        if (!ensureFirebaseReady()) {
            return AiInteractiveIntentResult(AiInteractiveIntentType.CHAT_OR_ANALYSIS)
        }

        val recentTurnsText = history
            .takeLast(6)
            .joinToString("\n") { turn ->
                val role = if (turn.fromUser) "المالك" else "المساعد"
                "$role: ${turn.text.take(280)}"
            }
            .ifBlank { "بداية محادثة جديدة." }

        val prompt = """
            أنت محلل النوايا التفاعلي لتطبيق محاسبي عربي حقيقي.
            حدّد نية المالك من الرسالة التالية مع مراعاة سياق المحادثة والحقائق الفعلية فقط:
            - إذا كانت تحية، سؤالاً استشارياً، استفساراً عن أزرار التطبيق أو مكان وظيفة، تحليلاً، أو متابعة لموضوع: اختر CHAT_OR_ANALYSIS.
            - إذا أراد تسجيل إيراد أو مصروف أو تحصيل أو سداد مورد أو تحويل: اختر CREATE_TRANSACTION واستخرج الحقول بدقة (لا تخترع مبلغاً غير مذكور).
            - إذا أراد تسجيل دين أو التزام أو قسط أو شيك أو كمبيالة: اختر CREATE_LIABILITY.
            - إذا أراد سداد دين أو قسط قائم: اختر PAY_LIABILITY.
            - إذا أراد تعديل أو حذف معاملة: اختر EDIT_TRANSACTION أو DELETE_TRANSACTION.

            سياق المحادثة الأخير:
            $recentTurnsText

            ملخص قاعدة البيانات الحالي:
            ${financialContext.take(1800)}

            رسالة المالك الحالية:
            "$userPrompt"
        """.trimIndent()

        return try {
            val rawJson = withTimeout(PRIMARY_TIMEOUT_MS) {
                val acc = StringBuilder()
                fastInteractiveRoutingModel.generateContentStream(prompt).collect { chunk ->
                    acc.append(chunk.text.orEmpty())
                }
                acc.toString()
            }
            if (rawJson.isBlank()) {
                return AiInteractiveIntentResult(AiInteractiveIntentType.CHAT_OR_ANALYSIS)
            }
            val obj = JSONObject(rawJson)
            val intentType = runCatching {
                AiInteractiveIntentType.valueOf(obj.optString("intentType", "CHAT_OR_ANALYSIS"))
            }.getOrDefault(AiInteractiveIntentType.CHAT_OR_ANALYSIS)

            val amountMinor = if (obj.has("amount") && !obj.isNull("amount")) {
                val amtVal = obj.optDouble("amount", Double.NaN)
                if (!amtVal.isNaN() && amtVal > 0.0) MoneyMath.parseToMinor(amtVal.toString()) else null
            } else {
                null
            }

            AiInteractiveIntentResult(
                intentType = intentType,
                txType = obj.optString("txType", "EXPENSE").ifBlank { "EXPENSE" },
                scope = obj.optString("scope", "COMPANY").ifBlank { "COMPANY" },
                amountMinor = amountMinor,
                currency = obj.optString("currency", "EGP").ifBlank { "EGP" },
                category = obj.optString("category", "").trim(),
                description = obj.optString("description", "").trim(),
                creditorName = obj.optString("creditorName", "").trim(),
                liabilityCategory = obj.optString("liabilityCategory", "COMPANY_DEBT").ifBlank { "COMPANY_DEBT" },
                paymentMethod = obj.optString("paymentMethod", "CASH").ifBlank { "CASH" },
                accountHint = obj.optString("accountHint").takeIf { it.isNotBlank() && it != "null" },
                projectHint = obj.optString("projectHint").takeIf { it.isNotBlank() && it != "null" },
                targetTxNumber = obj.optString("targetTxNumber").takeIf { it.isNotBlank() && it != "null" },
                useLatestTx = obj.optBoolean("useLatestTx", false),
                assistantMessage = obj.optString("assistantMessage", "").trim()
            )
        } catch (e: TimeoutCancellationException) {
            Log.w(AI_TAG, "Interactive intent analysis timed out; streaming full Gemini chat instead", e)
            AiInteractiveIntentResult(AiInteractiveIntentType.CHAT_OR_ANALYSIS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AI_TAG, "Interactive intent analysis fell back to streaming chat", e)
            AiInteractiveIntentResult(AiInteractiveIntentType.CHAT_OR_ANALYSIS)
        }
    }

    suspend fun parseVoiceOrTextTransaction(spokenText: String): ParsedVoiceTransaction {
        if (!ensureFirebaseReady()) {
            throw IllegalStateException("التحليل السحابي غير مهيأ على هذا الجهاز؛ اكتب الأمر مباشرة مثل: «تسجيل 2250 داخلين...» أو «سجل مصروف 250 جنيه».")
        }
        val prompt = """
            استخرج بيانات المعاملة المالية من النص العربي التالي بدقة:
            "$spokenText"
            إذا لم يُذكر الحساب الشخصي بوضوح فاعتبر النطاق COMPANY. وإذا لم تُذكر العملة فاعتبرها EGP.
        """.trimIndent()

        return try {
            val rawJson = runWithFallback(primaryExtractionModel, fallbackExtractionModel) { model ->
                val acc = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    acc.append(chunk.text.orEmpty())
                }
                acc.toString()
            }
            if (rawJson.isBlank()) throw IllegalStateException("فشل استخراج بيانات المعاملة.")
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
            Log.e(AI_TAG, "Transaction extraction timeout", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Transaction extraction failed", e)
            throw e
        }
    }

    suspend fun filterPoEvent(item: PoEventRecord): PoEventAiFilterOutcome {
        if (!ensureFirebaseReady()) {
            throw IllegalStateException("خدمة Gemini السحابية غير متوفرة حالياً.")
        }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(item.executionDate))
        val prompt = """
            قم بمراجعة وفلترة أمر الشراء / الطلب / الفعالية المالية التالية لصالح شركة الوطنية اللوجستية لتوريد المواد الغذائية:
            - العنوان: ${item.title}
            - النوع: ${item.type.arabicLabel}
            - الجهة/المورد/العميل: ${item.entityName}
            - مركز التكلفة: ${item.costCenter.arabicLabel}
            - المبلغ الإجمالي: ${item.totalAmount} ${item.currency}
            - وصف الأصناف والكميات: ${item.itemsDescription}
            - تاريخ التنفيذ: $dateStr

            المطلوب:
            تحقق من اكتمال البيانات، واكشف أي شذوذ أو نقص أو مخاطر، واعطنا ملخصاً مفلترًا واضحًا للمدير المالي، وأي تنبيهات، والقرار المقترح (APPROVED أو NEEDS_MODIFICATION).
        """.trimIndent()

        val rawJson = runWithFallback(primaryPoFilterModel, fallbackPoFilterModel) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                acc.append(chunk.text.orEmpty())
            }
            acc.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجع المساعد الذكي نتيجة فلترة.")
        }
        val json = JSONObject(rawJson)
        val summary = json.optString("summary", "تمت مراجعة البند بنجاح عبر المساعد الذكي.")
        val alerts = json.optString("alerts", "").takeIf { it.isNotBlank() && it != "null" }
        val decisionStr = json.optString("decision", "APPROVED")
        return PoEventAiFilterOutcome(
            summary = summary,
            alerts = alerts,
            needsModification = decisionStr.equals("NEEDS_MODIFICATION", ignoreCase = true)
        )
    }

    open suspend fun analyzeAttachedReport(
        file: AttachedReportFile,
        userInstruction: String,
        financialContext: String,
        ownerNames: List<String>
    ): ReportAnalysisResult {
        val ownerAliasDesc = ownerNames.filter { it.isNotBlank() }.distinct().joinToString("، ")
            .ifBlank { "المالك، أنا، الشركة الوطنية" }

        val promptText = buildString {
            appendLine("اسم الملف المرفق: ${file.displayName} (النوع: ${file.mimeType})")
            appendLine("الأسماء والصفات الدالة على المالك: $ownerAliasDesc")
            if (userInstruction.isNotBlank()) {
                appendLine("طلب المالك الخاص بهذا التقرير: $userInstruction")
            }
            if (!file.readNote.isNullOrBlank()) {
                appendLine("ملاحظة قراءة الملف: ${file.readNote}")
            }
            appendLine()
            appendLine("=== مرجع الحسابات الفعلية في النظام (للمطابقة فقط دون تعديل) ===")
            appendLine(financialContext.take(2200))
            if (!file.extractedText.isNullOrBlank()) {
                appendLine()
                appendLine("=== محتوى التقرير المستخرج ===")
                appendLine(file.extractedText.take(60_000))
            }
        }

        val inputContent = content {
            val inlineBytes = file.inlineBytes
            val inlineMime = file.inlineMimeType ?: file.mimeType
            if (inlineBytes != null && inlineBytes.isNotEmpty()) {
                inlineData(inlineBytes, inlineMime)
            }
            text(promptText)
        }

        if (!ensureFirebaseReady()) {
            val extracted = file.extractedText
            if (!extracted.isNullOrBlank()) {
                return ReportAnalyzerEngine.parseTextReportOffline(
                    fileName = file.displayName,
                    mimeType = file.mimeType,
                    rawText = extracted,
                    ownerNames = ownerNames
                )
            }
            throw IllegalStateException("تحليل الصور وملفات PDF يتطلب تفعيل Firebase السحابي؛ الملفات النصية وجداول CSV/Excel تعمل محلياً دون إنترنت.")
        }

        val rawJson = try {
            runWithFallback(primaryReportAnalysisModel, fallbackReportAnalysisModel) { model ->
                val acc = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    acc.append(chunk.text.orEmpty())
                }
                acc.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Gemini report analysis failed for ${file.displayName}", e)
            throw e
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجع الذكاء الاصطناعي نتيجة تحليل للتقرير.")
        }
        val root = JSONObject(rawJson)

        val summaryAr = root.optString("executiveSummaryAr", "").trim()

        val detectedOwners = mutableListOf<String>().apply {
            addAll(ownerNames)
            val arr = root.optJSONArray("ownerNamesDetected")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }.distinct()

        val parsedEntries = mutableListOf<ReportExtractedEntry>()
        val entriesArr = root.optJSONArray("entries")
        if (entriesArr != null) {
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.optJSONObject(i) ?: continue
                val amtDouble = obj.optDouble("amount", 0.0)
                val amtMinor = if (!amtDouble.isNaN() && amtDouble > 0.0) {
                    MoneyMath.parseToMinor(amtDouble.toString()) ?: 0L
                } else {
                    0L
                }
                val relation = runCatching {
                    OwnerReportRelation.valueOf(obj.optString("ownerRelation", "THIRD_PARTY"))
                }.getOrDefault(OwnerReportRelation.THIRD_PARTY)

                val scope = runCatching {
                    FinancialScope.valueOf(obj.optString("suggestedScope", "COMPANY"))
                }.getOrDefault(FinancialScope.COMPANY)

                val txType = runCatching {
                    TransactionType.valueOf(obj.optString("suggestedTxType", "EXPENSE"))
                }.getOrDefault(TransactionType.EXPENSE)

                parsedEntries.add(
                    ReportExtractedEntry(
                        fromParty = obj.optString("fromParty", "غير محدد").ifBlank { "غير محدد" },
                        toParty = obj.optString("toParty", "غير محدد").ifBlank { "غير محدد" },
                        description = obj.optString("description", "").trim(),
                        amountMinor = amtMinor,
                        currency = obj.optString("currency", "EGP").ifBlank { "EGP" },
                        ownerRelation = relation,
                        suggestedScope = scope,
                        suggestedTxType = txType,
                        dateHint = obj.optString("dateHint").takeIf { it.isNotBlank() && it != "null" },
                        notes = obj.optString("notes").takeIf { it != "null" }.orEmpty()
                    )
                )
            }
        }

        val unclearLines = mutableListOf<String>()
        val unclearArr = root.optJSONArray("missingOrUnclearLines")
        if (unclearArr != null) {
            for (i in 0 until unclearArr.length()) {
                val item = unclearArr.optString(i).trim()
                if (item.isNotBlank()) unclearLines.add(item)
            }
        }

        return ReportAnalyzerEngine.buildAnalysisResult(
            sourceFileName = file.displayName,
            sourceMimeType = file.mimeType,
            ownerNames = detectedOwners,
            executiveSummaryAr = summaryAr,
            entries = parsedEntries,
            missingOrUnclearLines = unclearLines
        )
    }
}
