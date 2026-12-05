package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FinancialScope(val arabicLabel: String) {
    PERSONAL("الحسابات الشخصية"),
    COMPANY("حسابات الشركة الوطنية اللوجستية");

    companion object {
        fun safeValueOf(raw: String?): FinancialScope =
            entries.firstOrNull { it.name == raw } ?: COMPANY
    }
}

enum class TxScope(val arabicLabel: String) {
    PERSONAL("شخصي"),
    COMPANY("الشركة"),
    INTER_ACCOUNT("بين الحسابات");

    companion object {
        fun safeValueOf(raw: String?): TxScope =
            entries.firstOrNull { it.name == raw } ?: COMPANY
    }
}

enum class AccountType(val arabicLabel: String) {
    CASHBOX("خزينة نقدية"),
    BANK("حساب بنكي"),
    WALLET("محفظة إلكترونية");

    companion object {
        fun safeValueOf(raw: String?): AccountType =
            entries.firstOrNull { it.name == raw } ?: CASHBOX
    }
}

enum class AssetCategory(val arabicLabel: String) {
    CASH_ON_HAND("نقدية باليد والخزينة"),
    BANK_ACCOUNT("أرصدة بنكية"),
    ELECTRONIC_WALLET("محافظ إلكترونية"),
    CUSTOMER_RECEIVABLE("مستحقات لدى العملاء"),
    INDIVIDUAL_RECEIVABLE("مستحقات لدى أفراد"),
    INVENTORY("مخزون خامات ومنتجات"),
    EQUIPMENT_FIXED("معدات وأصول ثابتة"),
    VEHICLES("مركبات ونقل"),
    OTHER("أصول أخرى");

    companion object {
        fun safeValueOf(raw: String?): AssetCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class LiabilityCategory(val arabicLabel: String) {
    PERSONAL_DEBT("ديون شخصية"),
    COMPANY_DEBT("ديون على الشركة"),
    SUPPLIER_BALANCE("أرصدة موردين"),
    CUSTOMER_ADVANCE("دفعات مقدمة من عملاء"),
    BANK_LOAN("قروض بنكية"),
    INSTALLMENT("أقساط مجدولة"),
    OUTSTANDING_CHECK("شيكات مستحقة الدفع"),
    PROMISSORY_NOTE("كمبيالات وإيصالات أمانة"),
    RENT("إيجارات"),
    SALARIES("رواتب والتزامات عمالة"),
    TAXES_GOV("ضرائب ورسوم حكومية"),
    OTHER("التزامات أخرى");

    companion object {
        fun safeValueOf(raw: String?): LiabilityCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PaymentSchedule(val arabicLabel: String) {
    ONE_TIME("دفعة واحدة"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري"),
    QUARTERLY("ربع سنوي"),
    CUSTOM("مخصص");

    companion object {
        fun safeValueOf(raw: String?): PaymentSchedule =
            entries.firstOrNull { it.name == raw } ?: ONE_TIME
    }
}

enum class RiskLevel(val arabicLabel: String, val weight: Int) {
    LOW("منخفض", 1),
    MEDIUM("متوسط", 2),
    HIGH_LEGAL("مخاطر قانونية عالية", 4),
    CRITICAL_OPERATIONAL("حرج لتشغيل الشركة", 3);

    companion object {
        fun safeValueOf(raw: String?): RiskLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class LiabilityStatus(val arabicLabel: String) {
    ACTIVE("قائم"),
    PARTIAL("سداد جزئي"),
    OVERDUE("متأخر"),
    SETTLED("مسدد بالكامل"),
    RESCHEDULED("معاد جدولته");

    companion object {
        fun safeValueOf(raw: String?): LiabilityStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ContactType(val arabicLabel: String) {
    CUSTOMER("عميل"),
    SUPPLIER("مورد"),
    INDIVIDUAL("فرد"),
    COMPANY("شركة"),
    CONTRACTING_ENTITY("جهة تعاقد"),
    BANK("بنك / مؤسسة مالية");

    companion object {
        fun safeValueOf(raw: String?): ContactType =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class ProjectCategory(val arabicLabel: String) {
    INSTITUTIONAL_CATERING("تغذية مؤسسية"),
    SCHOOL_FEEDING("تغذية مدرسية"),
    FACTORY_CATERING("تغذية مصانع"),
    FOOD_SUPPLY("توريد مواد غذائية"),
    CENTRAL_KITCHENS("مطابخ مركزية"),
    AGRICULTURAL_SOURCING("توريد حاصلات زراعية"),
    AGRICULTURAL_EXPORTS("تصدير حاصلات زراعية"),
    OTHER("مشروعات أخرى");

    companion object {
        fun safeValueOf(raw: String?): ProjectCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ProjectStatus(val arabicLabel: String) {
    PLANNED("مخطط"),
    ACTIVE("نشط"),
    ON_HOLD("معلق"),
    COMPLETED("مكتمل"),
    CANCELLED("ملغى");

    companion object {
        fun safeValueOf(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class TransactionType(val arabicLabel: String, val isOperationalIncome: Boolean, val isOperationalExpense: Boolean) {
    INCOME("إيراد تشغيلي", true, false),
    EXPENSE("مصروف تشغيلي", false, true),
    COLLECTION("تحصيل مستحقات", true, false),
    SUPPLIER_PAYMENT("سداد لمورد", false, true),
    CUSTOMER_PAYMENT("دفعة من عميل", true, false),
    CASH_DEPOSIT("إيداع نقدي", false, false),
    CASH_WITHDRAWAL("سحب نقدي", false, false),
    INTERNAL_TRANSFER("تحويل داخلي", false, false),
    OWNER_CONTRIBUTION("تمويل شخصي للشركة", false, false),
    OWNER_WITHDRAWAL("سحب شخصي من الشركة", false, false),
    LOAN_RECEIVED("قرض مستلم", false, false),
    LOAN_REPAYMENT("سداد قرض / التزام", false, false),
    REFUND("استرداد / مرتجع", false, false),
    ADJUSTMENT("تسوية محاسبية", false, false);

    companion object {
        fun safeValueOf(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class PaymentMethod(val arabicLabel: String) {
    CASH("نقدي"),
    BANK_TRANSFER("تحويل بنكي"),
    CHECK("شيك"),
    WALLET("محفظة إلكترونية"),
    CARD("بطاقة بنكية"),
    PROMISSORY_NOTE("كمبيالة"),
    OTHER("أخرى");

    companion object {
        fun safeValueOf(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class TransactionStatus(val arabicLabel: String) {
    POSTED("مرحل"),
    PENDING("معلق"),
    RECONCILED("مطابق"),
    VOIDED("ملغى");

    companion object {
        fun safeValueOf(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: POSTED
    }
}

enum class InventoryItemKind(val arabicLabel: String) {
    RAW_MATERIAL("مادة خام"),
    FINISHED_PRODUCT("منتج نهائي"),
    PACKAGING("مواد تعبئة وتغليف");

    companion object {
        fun safeValueOf(raw: String?): InventoryItemKind =
            entries.firstOrNull { it.name == raw } ?: RAW_MATERIAL
    }
}

enum class StockMovementType(val arabicLabel: String) {
    PURCHASE("شراء وارد"),
    ISSUE_TO_PRODUCTION("صرف للإنتاج"),
    RETURN("مرتجع للمخزن"),
    WASTE("هالك / فاقد"),
    ADJUSTMENT("تسوية جرد");

    companion object {
        fun safeValueOf(raw: String?): StockMovementType =
            entries.firstOrNull { it.name == raw } ?: PURCHASE
    }
}

enum class IncotermModel(val arabicLabel: String) {
    EXW("EXW - تسليم المصنع/المزرعة"),
    FOB("FOB - تسليم ظهر السفينة"),
    CIF("CIF - شامل الشحن والتأمين");

    companion object {
        fun safeValueOf(raw: String?): IncotermModel =
            entries.firstOrNull { it.name == raw } ?: FOB
    }
}

enum class AuditAction(val arabicLabel: String) {
    CREATE("إضافة"),
    UPDATE("تعديل"),
    DELETE("حذف"),
    RESTORE("استعادة نسخة"),
    LOGIN("تسجيل دخول"),
    LOGOUT("تسجيل خروج"),
    EXPORT("تصدير بيانات");

    companion object {
        fun safeValueOf(raw: String?): AuditAction =
            entries.firstOrNull { it.name == raw } ?: CREATE
    }
}

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = AccountType.CASHBOX.name,
    val scope: String = FinancialScope.COMPANY.name,
    val currency: String = "EGP",
    val openingBalanceMinor: Long = 0L,
    val currentBalanceMinor: Long = 0L,
    val bankName: String? = null,
    val accountNumberLast4: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(120),
        "accountType" to accountType,
        "scope" to scope,
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "openingBalanceMinor" to openingBalanceMinor,
        "currentBalanceMinor" to currentBalanceMinor,
        "bankName" to bankName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "accountNumberLast4" to accountNumberLast4?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "archived" to archived,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AssetRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = AssetCategory.CASH_ON_HAND.name,
    val scope: String = FinancialScope.COMPANY.name,
    val valueMinor: Long = 0L,
    val currency: String = "EGP",
    val locationOrAccount: String = "",
    val valuationDateMillis: Long = 0L,
    val attachmentRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(150),
        "category" to category,
        "scope" to scope,
        "valueMinor" to valueMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "locationOrAccount" to locationOrAccount.trim().ifEmpty { "غير محدد" }.take(150),
        "valuationDateMillis" to valuationDateMillis,
        "attachmentRef" to attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class LiabilityRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val creditorName: String = "",
    val category: String = LiabilityCategory.COMPANY_DEBT.name,
    val scope: String = FinancialScope.COMPANY.name,
    val originalAmountMinor: Long = 0L,
    val paidAmountMinor: Long = 0L,
    val remainingAmountMinor: Long = 0L,
    val currency: String = "EGP",
    val dueDateMillis: Long = 0L,
    val paymentSchedule: String = PaymentSchedule.ONE_TIME.name,
    val riskLevel: String = RiskLevel.MEDIUM.name,
    val negotiable: Boolean = true,
    val penaltyRateBps: Long = 0L,
    val status: String = LiabilityStatus.ACTIVE.name,
    val attachmentRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(150),
        "creditorName" to creditorName.trim().take(150),
        "category" to category,
        "scope" to scope,
        "originalAmountMinor" to originalAmountMinor.coerceAtLeast(0L),
        "paidAmountMinor" to paidAmountMinor.coerceAtLeast(0L),
        "remainingAmountMinor" to remainingAmountMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "dueDateMillis" to dueDateMillis,
        "paymentSchedule" to paymentSchedule,
        "riskLevel" to riskLevel,
        "negotiable" to negotiable,
        "penaltyRateBps" to penaltyRateBps.coerceAtLeast(0L),
        "status" to status,
        "attachmentRef" to attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ContactRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactType: String = ContactType.CUSTOMER.name,
    val scope: String = FinancialScope.COMPANY.name,
    val phone: String? = null,
    val email: String? = null,
    val address: String? = null,
    val openingBalanceMinor: Long = 0L,
    val totalInvoicedMinor: Long = 0L,
    val totalPaidMinor: Long = 0L,
    val remainingBalanceMinor: Long = 0L,
    val currency: String = "EGP",
    val attachmentRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(150),
        "contactType" to contactType,
        "scope" to scope,
        "phone" to phone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
        "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
        "openingBalanceMinor" to openingBalanceMinor,
        "totalInvoicedMinor" to totalInvoicedMinor,
        "totalPaidMinor" to totalPaidMinor,
        "remainingBalanceMinor" to remainingBalanceMinor,
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "attachmentRef" to attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ProjectRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = ProjectCategory.FOOD_SUPPLY.name,
    val clientContactId: String? = null,
    val clientName: String = "",
    val contractReference: String? = null,
    val startDateMillis: Long = 0L,
    val endDateMillis: Long = 0L,
    val contractValueMinor: Long = 0L,
    val currency: String = "EGP",
    val status: String = ProjectStatus.ACTIVE.name,
    val directCostBudgetMinor: Long = 0L,
    val indirectCostBudgetMinor: Long = 0L,
    val documentRef: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(160),
        "category" to category,
        "clientContactId" to clientContactId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "clientName" to clientName.trim().ifEmpty { "غير محدد" }.take(150),
        "contractReference" to contractReference?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "startDateMillis" to startDateMillis,
        "endDateMillis" to endDateMillis,
        "contractValueMinor" to contractValueMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "status" to status,
        "directCostBudgetMinor" to directCostBudgetMinor.coerceAtLeast(0L),
        "indirectCostBudgetMinor" to indirectCostBudgetMinor.coerceAtLeast(0L),
        "documentRef" to documentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txNumber: String = "",
    val txDateMillis: Long = 0L,
    val scope: String = TxScope.COMPANY.name,
    val txType: String = TransactionType.EXPENSE.name,
    val category: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val targetAccountId: String? = null,
    val targetAccountName: String? = null,
    val projectId: String? = null,
    val projectName: String? = null,
    val contactId: String? = null,
    val contactName: String? = null,
    val liabilityId: String? = null,
    val amountMinor: Long = 0L,
    val currency: String = "EGP",
    val exchangeRateScaled: Long = 10_000L,
    val egpEquivalentMinor: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val description: String = "",
    val attachmentRef: String? = null,
    val status: String = TransactionStatus.POSTED.name,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "txNumber" to txNumber.trim().take(64),
        "txDateMillis" to txDateMillis,
        "scope" to scope,
        "txType" to txType,
        "category" to category.trim().ifEmpty { "عام" }.take(100),
        "accountId" to accountId.trim().take(128),
        "accountName" to accountName.trim().ifEmpty { "غير محدد" }.take(120),
        "targetAccountId" to targetAccountId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "targetAccountName" to targetAccountName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
        "projectId" to projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "projectName" to projectName?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
        "contactId" to contactId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "contactName" to contactName?.trim()?.takeIf { it.isNotEmpty() }?.take(150),
        "liabilityId" to liabilityId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "amountMinor" to amountMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "exchangeRateScaled" to exchangeRateScaled.coerceAtLeast(1L),
        "egpEquivalentMinor" to egpEquivalentMinor.coerceAtLeast(0L),
        "paymentMethod" to paymentMethod,
        "description" to description.trim().ifEmpty { "معاملة مالية" }.take(300),
        "attachmentRef" to attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "status" to status,
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val itemKind: String = InventoryItemKind.RAW_MATERIAL.name,
    val baseUnit: String = "KILOGRAM",
    val currentQtyScaled: Long = 0L,
    val minStockQtyScaled: Long = 0L,
    val weightedAvgCostMilliMinor: Long = 0L,
    val lastPurchaseCostMilliMinor: Long = 0L,
    val currency: String = "EGP",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(150),
        "itemKind" to itemKind,
        "baseUnit" to baseUnit,
        "currentQtyScaled" to currentQtyScaled.coerceAtLeast(0L),
        "minStockQtyScaled" to minStockQtyScaled.coerceAtLeast(0L),
        "weightedAvgCostMilliMinor" to weightedAvgCostMilliMinor.coerceAtLeast(0L),
        "lastPurchaseCostMilliMinor" to lastPurchaseCostMilliMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val movementType: String = StockMovementType.PURCHASE.name,
    val quantityInputScaled: Long = 0L,
    val inputUnit: String = "KILOGRAM",
    val quantityBaseScaled: Long = 0L,
    val unitCostMilliMinor: Long = 0L,
    val totalCostMinor: Long = 0L,
    val supplierContactId: String? = null,
    val supplierName: String? = null,
    val projectId: String? = null,
    val movementDateMillis: Long = 0L,
    val reason: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "itemId" to itemId.trim().take(128),
        "itemName" to itemName.trim().take(150),
        "movementType" to movementType,
        "quantityInputScaled" to quantityInputScaled,
        "inputUnit" to inputUnit.trim().take(30),
        "quantityBaseScaled" to quantityBaseScaled,
        "unitCostMilliMinor" to unitCostMilliMinor.coerceAtLeast(0L),
        "totalCostMinor" to totalCostMinor.coerceAtLeast(0L),
        "supplierContactId" to supplierContactId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "supplierName" to supplierName?.trim()?.takeIf { it.isNotEmpty() }?.take(150),
        "projectId" to projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "movementDateMillis" to movementDateMillis,
        "reason" to reason?.trim()?.takeIf { it.isNotEmpty() }?.take(250),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class RecipeIngredient(
    val itemId: String = "",
    val itemName: String = "",
    val quantityScaled: Long = 0L,
    val unit: String = "KILOGRAM",
    val unitCostMilliMinor: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "itemId" to itemId,
        "itemName" to itemName,
        "quantityScaled" to quantityScaled,
        "unit" to unit,
        "unitCostMilliMinor" to unitCostMilliMinor
    )
}

@Keep
@IgnoreExtraProperties
data class RecipeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "",
    val revisionNumber: Long = 1L,
    val servingsCount: Long = 1L,
    val prepLossPercentBps: Long = 0L,
    val finalUsableQtyScaled: Long = 10_000L,
    val usableUnit: String = "KILOGRAM",
    val packagingCostMinor: Long = 0L,
    val laborCostMinor: Long = 0L,
    val energyCostMinor: Long = 0L,
    val transportCostMinor: Long = 0L,
    val overheadCostMinor: Long = 0L,
    val sellingPricePerServingMinor: Long = 0L,
    val currency: String = "EGP",
    val ingredients: List<RecipeIngredient> = emptyList(),
    val revisionNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(150),
        "category" to category.trim().ifEmpty { "وجبات" }.take(100),
        "revisionNumber" to revisionNumber.coerceAtLeast(1L),
        "servingsCount" to servingsCount.coerceAtLeast(1L),
        "prepLossPercentBps" to prepLossPercentBps.coerceIn(0L, 9900L),
        "finalUsableQtyScaled" to finalUsableQtyScaled.coerceAtLeast(1L),
        "usableUnit" to usableUnit.trim().ifEmpty { "KILOGRAM" }.take(30),
        "packagingCostMinor" to packagingCostMinor.coerceAtLeast(0L),
        "laborCostMinor" to laborCostMinor.coerceAtLeast(0L),
        "energyCostMinor" to energyCostMinor.coerceAtLeast(0L),
        "transportCostMinor" to transportCostMinor.coerceAtLeast(0L),
        "overheadCostMinor" to overheadCostMinor.coerceAtLeast(0L),
        "sellingPricePerServingMinor" to sellingPricePerServingMinor.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "ingredients" to ingredients.take(50).map { it.toMap() },
        "revisionNotes" to revisionNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ProductionRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recipeId: String = "",
    val recipeName: String = "",
    val projectId: String? = null,
    val plannedQtyScaled: Long = 0L,
    val actualQtyScaled: Long = 0L,
    val theoreticalConsumedCostMinor: Long = 0L,
    val actualConsumedCostMinor: Long = 0L,
    val returnedCostMinor: Long = 0L,
    val wasteCostMinor: Long = 0L,
    val damagedQtyScaled: Long = 0L,
    val lossReason: String? = null,
    val runDateMillis: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "recipeId" to recipeId.trim().take(128),
        "recipeName" to recipeName.trim().take(150),
        "projectId" to projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "plannedQtyScaled" to plannedQtyScaled.coerceAtLeast(0L),
        "actualQtyScaled" to actualQtyScaled.coerceAtLeast(0L),
        "theoreticalConsumedCostMinor" to theoreticalConsumedCostMinor.coerceAtLeast(0L),
        "actualConsumedCostMinor" to actualConsumedCostMinor.coerceAtLeast(0L),
        "returnedCostMinor" to returnedCostMinor.coerceAtLeast(0L),
        "wasteCostMinor" to wasteCostMinor.coerceAtLeast(0L),
        "damagedQtyScaled" to damagedQtyScaled.coerceAtLeast(0L),
        "lossReason" to lossReason?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
        "runDateMillis" to runDateMillis,
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CateringCosting(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contractTitle: String = "",
    val projectId: String? = null,
    val beneficiariesCount: Long = 0L,
    val mealsPerDay: Long = 1L,
    val operatingDays: Long = 1L,
    val sellingPricePerMealMinor: Long = 0L,
    val foodCostPerMealMinor: Long = 0L,
    val packagingCostPerMealMinor: Long = 0L,
    val laborCostTotalMinor: Long = 0L,
    val transportCostTotalMinor: Long = 0L,
    val fuelCostTotalMinor: Long = 0L,
    val utilitiesCostTotalMinor: Long = 0L,
    val managementOverheadMinor: Long = 0L,
    val otherDirectCostMinor: Long = 0L,
    val collectionLagDays: Long = 30L,
    val currency: String = "EGP",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "contractTitle" to contractTitle.trim().take(160),
        "projectId" to projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "beneficiariesCount" to beneficiariesCount.coerceAtLeast(0L),
        "mealsPerDay" to mealsPerDay.coerceAtLeast(0L),
        "operatingDays" to operatingDays.coerceAtLeast(0L),
        "sellingPricePerMealMinor" to sellingPricePerMealMinor.coerceAtLeast(0L),
        "foodCostPerMealMinor" to foodCostPerMealMinor.coerceAtLeast(0L),
        "packagingCostPerMealMinor" to packagingCostPerMealMinor.coerceAtLeast(0L),
        "laborCostTotalMinor" to laborCostTotalMinor.coerceAtLeast(0L),
        "transportCostTotalMinor" to transportCostTotalMinor.coerceAtLeast(0L),
        "fuelCostTotalMinor" to fuelCostTotalMinor.coerceAtLeast(0L),
        "utilitiesCostTotalMinor" to utilitiesCostTotalMinor.coerceAtLeast(0L),
        "managementOverheadMinor" to managementOverheadMinor.coerceAtLeast(0L),
        "otherDirectCostMinor" to otherDirectCostMinor.coerceAtLeast(0L),
        "collectionLagDays" to collectionLagDays.coerceAtLeast(0L),
        "currency" to currency.ifBlank { "EGP" }.take(10),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ExportCosting(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shipmentName: String = "",
    val cropName: String = "",
    val incoterm: String = IncotermModel.FOB.name,
    val projectId: String? = null,
    val grossPurchasedKgScaled: Long = 0L,
    val rejectedKgScaled: Long = 0L,
    val purchaseCostMinor: Long = 0L,
    val harvestingCostMinor: Long = 0L,
    val sortingGradingCostMinor: Long = 0L,
    val washingTreatmentLabCostMinor: Long = 0L,
    val packagingCostMinor: Long = 0L,
    val storageRefrigCostMinor: Long = 0L,
    val internalTransportCostMinor: Long = 0L,
    val customsClearanceCostMinor: Long = 0L,
    val shippingCostMinor: Long = 0L,
    val insuranceCostMinor: Long = 0L,
    val bankFeesCostMinor: Long = 0L,
    val exportDocsOtherCostMinor: Long = 0L,
    val sellingCurrency: String = "USD",
    val exchangeRateToEgpScaled: Long = 10_000L,
    val exchangeRateDateMillis: Long = 0L,
    val sellingPricePerTonForeignMinor: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "shipmentName" to shipmentName.trim().take(160),
        "cropName" to cropName.trim().take(120),
        "incoterm" to incoterm,
        "projectId" to projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        "grossPurchasedKgScaled" to grossPurchasedKgScaled.coerceAtLeast(0L),
        "rejectedKgScaled" to rejectedKgScaled.coerceAtLeast(0L),
        "purchaseCostMinor" to purchaseCostMinor.coerceAtLeast(0L),
        "harvestingCostMinor" to harvestingCostMinor.coerceAtLeast(0L),
        "sortingGradingCostMinor" to sortingGradingCostMinor.coerceAtLeast(0L),
        "washingTreatmentLabCostMinor" to washingTreatmentLabCostMinor.coerceAtLeast(0L),
        "packagingCostMinor" to packagingCostMinor.coerceAtLeast(0L),
        "storageRefrigCostMinor" to storageRefrigCostMinor.coerceAtLeast(0L),
        "internalTransportCostMinor" to internalTransportCostMinor.coerceAtLeast(0L),
        "customsClearanceCostMinor" to customsClearanceCostMinor.coerceAtLeast(0L),
        "shippingCostMinor" to shippingCostMinor.coerceAtLeast(0L),
        "insuranceCostMinor" to insuranceCostMinor.coerceAtLeast(0L),
        "bankFeesCostMinor" to bankFeesCostMinor.coerceAtLeast(0L),
        "exportDocsOtherCostMinor" to exportDocsOtherCostMinor.coerceAtLeast(0L),
        "sellingCurrency" to sellingCurrency.ifBlank { "USD" }.take(10),
        "exchangeRateToEgpScaled" to exchangeRateToEgpScaled.coerceAtLeast(1L),
        "exchangeRateDateMillis" to exchangeRateDateMillis,
        "sellingPricePerTonForeignMinor" to sellingPricePerTonForeignMinor.coerceAtLeast(0L),
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = AuditAction.CREATE.name,
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val beforeSnapshot: String? = null,
    val afterSnapshot: String? = null,
    val performedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "action" to action,
        "entityType" to entityType.trim().take(64),
        "entityId" to entityId.trim().take(128),
        "summary" to summary.trim().take(500),
        "beforeSnapshot" to beforeSnapshot?.take(2000),
        "afterSnapshot" to afterSnapshot?.take(2000),
        "performedByEmail" to performedByEmail.ifBlank { "owner" }.take(160),
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val defaultCurrency: String = "EGP",
    val lowCashAlertThresholdMinor: Long = 500_000L, // 5,000 EGP configurable threshold
    val upcomingDueDays: Long = 7L,
    val wasteAlertPercentBps: Long = 500L, // 5%
    val alertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "defaultCurrency" to defaultCurrency.ifBlank { "EGP" }.take(10),
        "lowCashAlertThresholdMinor" to lowCashAlertThresholdMinor.coerceAtLeast(0L),
        "upcomingDueDays" to upcomingDueDays.coerceAtLeast(1L),
        "wasteAlertPercentBps" to wasteAlertPercentBps.coerceAtLeast(0L),
        "alertsEnabled" to alertsEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SettlementLineItem(
    val id: String = "",
    val categoryOrPeriod: String = "",
    val description: String = "",
    val amountMinor: Long = 0L,
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class SettlementStatementRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "كشف حساب وتسوية (لنا وعلينا)",
    val partyName: String = "",
    val scope: String = FinancialScope.COMPANY.name,
    val currency: String = "EGP",
    val credits: List<SettlementLineItem> = emptyList(), // أولاً: اللي لينا (عمولات / مستحقات)
    val debits: List<SettlementLineItem> = emptyList(),  // ثانياً: اللي علينا / المخصوم (مسحوبات / سلف / مصروفات)
    val totalCreditsMinor: Long = 0L,
    val totalDebitsMinor: Long = 0L,
    val netBalanceMinor: Long = 0L, // موجب = مستحق لنا | سالب = مستحق علينا
    val linkedContactId: String? = null,
    val linkedLiabilityId: String? = null,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

