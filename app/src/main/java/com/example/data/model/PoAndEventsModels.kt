package com.example.data.model

import androidx.annotation.Keep

@Keep
enum class PoEventType(val arabicLabel: String) {
    PURCHASE_ORDER("أمر شراء PO"),
    QUOTATION("عرض سعر"),
    SUPPLY_CATERING_ORDER("طلب توريد / إعاشة"),
    OPERATIONAL_EVENT("فعالية / حدث تشغيلي");

    companion object {
        fun safeValueOf(raw: String?): PoEventType =
            entries.firstOrNull { it.name == raw } ?: PURCHASE_ORDER
    }
}

@Keep
enum class PoEventStatus(val arabicLabel: String, val arabicDescription: String) {
    DRAFT("مسودة", "بانتظار الإذن (لم يُرسل للمدير المالي)"),
    PENDING_AI_FILTER("قيد الفلترة الذكية", "تم الإذن — جارٍ مراجعة الذكاء الاصطناعي"),
    APPROVED("معتمد", "تم الاعتماد من المدير المالي ومطابقة المخازن"),
    NEEDS_MODIFICATION("يحتاج تعديل", "تنبيهات من فلترة الذكاء الاصطناعي — بانتظار المراجعة"),
    REJECTED("مرفوض", "مرفوض من الإدارة المالية");

    companion object {
        fun safeValueOf(raw: String?): PoEventStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
enum class CostCenter(val arabicLabel: String) {
    CATERING_AND_MEALS("الإعاشة والوجبات"),
    SCHOOL_NUTRITION("التوريدات الغذائية والتغذية المدرسية"),
    AGRO_EXPORTS("الحاصلات الزراعية والتصدير والأعلاف"),
    CUSTODY_SETTLEMENTS("حسابات العهد والتسويات");

    companion object {
        fun safeValueOf(raw: String?): CostCenter =
            entries.firstOrNull { it.name == raw } ?: CATERING_AND_MEALS
    }
}

@Keep
data class PoEventRecord(
    val id: String,
    val type: PoEventType,
    val title: String,
    val entityName: String, // Customer or Supplier
    val costCenter: CostCenter,
    val currency: String, // EGP / USD
    val totalAmount: Double,
    val itemsDescription: String, // الأصناف والكميات والوحدات والأسعار
    val executionDate: Long,
    val status: PoEventStatus = PoEventStatus.DRAFT,
    val authorizedByOwner: Boolean = false, // هل أذن المالك بإرساله؟
    val authorizationTimestamp: Long? = null,
    val aiFilterSummary: String? = null,
    val aiAlerts: String? = null,
    val cfoDecision: String? = null,
    val auditTrail: String = "أنشئ بواسطة المالك",
    val createdAt: Long = System.currentTimeMillis()
)
