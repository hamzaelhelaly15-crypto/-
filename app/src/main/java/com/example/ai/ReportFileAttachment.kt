package com.example.ai

import com.example.data.model.FinancialScope
import com.example.data.model.TransactionType
import java.util.UUID

data class AttachedReportFile(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String? = null,
    val inlineBytes: ByteArray? = null,
    val inlineMimeType: String? = null,
    val readNote: String? = null
) {
    val fileCategoryLabel: String
        get() = when {
            mimeType.startsWith("image/") -> "صورة / لقطة"
            mimeType == "application/pdf" -> "مستند PDF"
            displayName.endsWith(".xlsx", true) || displayName.endsWith(".xls", true) ||
                displayName.endsWith(".csv", true) || displayName.endsWith(".ods", true) -> "جدول بيانات"
            displayName.endsWith(".docx", true) || displayName.endsWith(".doc", true) ||
                displayName.endsWith(".odt", true) -> "مستند Word"
            mimeType.startsWith("audio/") -> "ملف صوتي"
            mimeType.startsWith("video/") -> "ملف فيديو"
            !extractedText.isNullOrBlank() -> "ملف نصي / تقرير"
            else -> "ملف مرفق"
        }

    val humanSizeLabel: String
        get() = when {
            sizeBytes < 1024L -> "$sizeBytes بايت"
            sizeBytes < 1024L * 1024L -> "${(sizeBytes / 1024.0).toInt().coerceAtLeast(1)} ك.ب"
            else -> String.format(java.util.Locale.US, "%.1f م.ب", sizeBytes / (1024.0 * 1024.0))
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttachedReportFile) return false
        return id == other.id && uriString == other.uriString && displayName == other.displayName
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + uriString.hashCode()
        result = 31 * result + displayName.hashCode()
        return result
    }
}

enum class OwnerReportRelation(val arabicLabel: String, val shortLabel: String) {
    FOR_ME("لي / مستحق لي", "ليا"),
    ON_ME("عليّ / مستحق عليّ", "عليا"),
    TAKEN("واخد / مقبوض", "واخد"),
    THIRD_PARTY("بين أطراف أخرى", "أطراف")
}

data class ReportExtractedEntry(
    val id: String = UUID.randomUUID().toString(),
    val fromParty: String,
    val toParty: String,
    val description: String,
    val amountMinor: Long,
    val currency: String = "EGP",
    val ownerRelation: OwnerReportRelation,
    val suggestedScope: FinancialScope = FinancialScope.COMPANY,
    val suggestedTxType: TransactionType = TransactionType.EXPENSE,
    val dateHint: String? = null,
    val notes: String = ""
) {
    val isImportableToAccount: Boolean
        get() = amountMinor > 0L
}

data class ReportPartySummary(
    val partyName: String,
    val gaveTotalMinor: Long,
    val tookTotalMinor: Long,
    val netForOwnerMinor: Long,
    val entryCount: Int,
    val statusLabel: String
)

data class ReportAnalysisResult(
    val id: String = UUID.randomUUID().toString(),
    val sourceFileName: String,
    val sourceMimeType: String,
    val analyzedAtMillis: Long = System.currentTimeMillis(),
    val ownerNamesDetected: List<String>,
    val executiveSummaryAr: String,
    val entries: List<ReportExtractedEntry>,
    val totalForMeMinor: Long,
    val totalOnMeMinor: Long,
    val totalTakenMinor: Long,
    val totalThirdPartyMinor: Long,
    val netOwnerPositionMinor: Long,
    val positionVerdictLabel: String,
    val partySummaries: List<ReportPartySummary>,
    val missingOrUnclearLines: List<String> = emptyList()
)

data class AccountReportFilter(
    val reportId: String,
    val sourceFileName: String,
    val selectedParty: String? = null,
    val selectedRelation: OwnerReportRelation? = null,
    val queryKeywords: List<String> = emptyList(),
    val summaryLabel: String
)
