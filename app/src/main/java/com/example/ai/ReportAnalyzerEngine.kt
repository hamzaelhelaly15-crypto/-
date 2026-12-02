package com.example.ai

import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import java.util.Locale
import kotlin.math.abs

object ReportAnalyzerEngine {

    private val ownerAliasTokens = listOf(
        "انا", "أنا", "المالك", "نفسي", "لي", "ليا", "علي", "عليا", "عليّ",
        "الشركة", "شركتي", "الشركة الوطنية", "الخزينة", "حسابي"
    )

    fun buildAnalysisResult(
        sourceFileName: String,
        sourceMimeType: String,
        ownerNames: List<String>,
        executiveSummaryAr: String,
        entries: List<ReportExtractedEntry>,
        missingOrUnclearLines: List<String> = emptyList()
    ): ReportAnalysisResult {
        var totalForMe = 0L
        var totalOnMe = 0L
        var totalTaken = 0L
        var totalThirdParty = 0L

        entries.forEach { entry ->
            val amt = entry.amountMinor.coerceAtLeast(0L)
            when (entry.ownerRelation) {
                OwnerReportRelation.FOR_ME -> totalForMe += amt
                OwnerReportRelation.ON_ME -> totalOnMe += amt
                OwnerReportRelation.TAKEN -> totalTaken += amt
                OwnerReportRelation.THIRD_PARTY -> totalThirdParty += amt
            }
        }

        val netPosition = totalForMe - totalOnMe
        val verdict = when {
            netPosition > 0L -> "صافي لك: ${MoneyMath.formatMoney(netPosition)}"
            netPosition < 0L -> "صافي عليك: ${MoneyMath.formatMoney(abs(netPosition))}"
            else -> "الموقف متوازن (صفر)"
        }

        val partySummaries = computePartySummaries(entries, ownerNames)

        val autoSummary = if (executiveSummaryAr.isNotBlank()) {
            executiveSummaryAr
        } else {
            buildString {
                appendLine("ملخص تحليل التقرير ($sourceFileName):")
                appendLine("• إجمالي اللي ليا: ${MoneyMath.formatMoney(totalForMe)}")
                appendLine("• إجمالي اللي عليا: ${MoneyMath.formatMoney(totalOnMe)}")
                appendLine("• إجمالي اللي واخده / مقبوض: ${MoneyMath.formatMoney(totalTaken)}")
                if (totalThirdParty > 0L) {
                    appendLine("• معاملات بين أطراف أخرى: ${MoneyMath.formatMoney(totalThirdParty)}")
                }
                append("• الموقف النهائي: $verdict")
            }
        }

        return ReportAnalysisResult(
            sourceFileName = sourceFileName,
            sourceMimeType = sourceMimeType,
            ownerNamesDetected = ownerNames.distinct(),
            executiveSummaryAr = autoSummary,
            entries = entries,
            totalForMeMinor = totalForMe,
            totalOnMeMinor = totalOnMe,
            totalTakenMinor = totalTaken,
            totalThirdPartyMinor = totalThirdParty,
            netOwnerPositionMinor = netPosition,
            positionVerdictLabel = verdict,
            partySummaries = partySummaries,
            missingOrUnclearLines = missingOrUnclearLines
        )
    }

    private fun computePartySummaries(
        entries: List<ReportExtractedEntry>,
        ownerNames: List<String>
    ): List<ReportPartySummary> {
        data class Acc(var gave: Long = 0L, var took: Long = 0L, var netForOwner: Long = 0L, var count: Int = 0)
        val map = linkedMapOf<String, Acc>()

        fun isOwnerParty(name: String): Boolean {
            val n = normalizeArabic(name)
            return ownerAliasTokens.any { n == normalizeArabic(it) || n.contains(normalizeArabic(it)) } ||
                ownerNames.any { it.isNotBlank() && n.contains(normalizeArabic(it)) }
        }

        entries.forEach { e ->
            val amt = e.amountMinor.coerceAtLeast(0L)
            val fromClean = e.fromParty.trim().ifBlank { "غير محدد" }
            val toClean = e.toParty.trim().ifBlank { "غير محدد" }

            val fromIsOwner = isOwnerParty(fromClean)
            val toIsOwner = isOwnerParty(toClean)

            if (!fromIsOwner) {
                val acc = map.getOrPut(fromClean) { Acc() }
                acc.gave += amt
                acc.count += 1
                when (e.ownerRelation) {
                    OwnerReportRelation.FOR_ME -> acc.netForOwner += amt
                    OwnerReportRelation.ON_ME -> acc.netForOwner -= amt
                    OwnerReportRelation.TAKEN -> acc.netForOwner -= amt
                    OwnerReportRelation.THIRD_PARTY -> Unit
                }
            }
            if (!toIsOwner && !toClean.equals(fromClean, ignoreCase = true)) {
                val acc = map.getOrPut(toClean) { Acc() }
                acc.took += amt
                acc.count += 1
                when (e.ownerRelation) {
                    OwnerReportRelation.FOR_ME -> acc.netForOwner += amt
                    OwnerReportRelation.ON_ME -> acc.netForOwner -= amt
                    OwnerReportRelation.TAKEN -> acc.netForOwner += amt
                    OwnerReportRelation.THIRD_PARTY -> Unit
                }
            }
        }

        return map.entries.map { (party, acc) ->
            val label = when {
                acc.netForOwner > 0L -> "لي عنده ${MoneyMath.formatMoney(acc.netForOwner)}"
                acc.netForOwner < 0L -> "له عندي ${MoneyMath.formatMoney(abs(acc.netForOwner))}"
                acc.gave > 0L || acc.took > 0L -> "حساب متوازن / بين أطراف"
                else -> "متصفي"
            }
            ReportPartySummary(
                partyName = party,
                gaveTotalMinor = acc.gave,
                tookTotalMinor = acc.took,
                netForOwnerMinor = acc.netForOwner,
                entryCount = acc.count,
                statusLabel = label
            )
        }.sortedByDescending { abs(it.netForOwnerMinor) + it.gaveTotalMinor + it.tookTotalMinor }
    }

    /**
     * Deterministic offline parser for plain-text / CSV / DOCX / XLSX reports written in Arabic
     * e.g. "أحمد ادى محمود 5000", "ليا عند سالم 3000", "عليا لمورد الدقيق 2000", "اخدت من خالد 1500"
     */
    fun parseTextReportOffline(
        fileName: String,
        mimeType: String,
        rawText: String,
        ownerNames: List<String> = listOf("المالك", "أنا", "الشركة")
    ): ReportAnalysisResult {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val entries = mutableListOf<ReportExtractedEntry>()
        val unclear = mutableListOf<String>()

        val gaveRegex = Regex("""^(.+?)\s+(?:ادى|أدى|اعطى|أعطى|دفع\s+ل|دفع\s+إلى|دفع\s+الى|سلم|سلّم|حول\s+ل|حوّل\s+ل)\s+(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:[.,]\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val forMeRegex = Regex("""^(?:ليا|لي|لنا|مستحق\s+لي|عند)\s+(?:عند|على|من)?\s*(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:[.,]\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val onMeRegex = Regex("""^(?:عليا|علي|عليّ|علينا|مستحق\s+علي|مطلوب\s+مني)\s+(?:ل|لـ|إلى|الى)?\s*(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:[.,]\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val takenRegex = Regex("""^(?:واخد|اخدت|أخذت|استلمت|قبضت|حصلت)\s+(?:من\s+)?(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:[.,]\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val fallbackAmountRegex = Regex("""(\d+(?:[.,]\d{1,2})?)""")

        lines.forEach { rawLine ->
            val cleanLine = convertArabicDigits(rawLine)
                .replace(',', '.')
                .replace('،', ' ')
                .replace(Regex("""\s+"""), " ")
                .trim()

            // Skip obvious table header lines
            if (cleanLine.startsWith("===") || (cleanLine.contains("المبلغ") && !fallbackAmountRegex.containsMatchIn(cleanLine))) {
                return@forEach
            }

            val scope = if (cleanLine.contains("شخصي")) FinancialScope.PERSONAL else FinancialScope.COMPANY
            val currency = when {
                cleanLine.contains("دولار") || cleanLine.contains("USD", true) -> "USD"
                cleanLine.contains("ريال") || cleanLine.contains("SAR", true) -> "SAR"
                else -> "EGP"
            }

            val gaveMatch = gaveRegex.matchEntire(cleanLine)
            val forMeMatch = if (gaveMatch == null) forMeRegex.matchEntire(cleanLine) else null
            val onMeMatch = if (gaveMatch == null && forMeMatch == null) onMeRegex.matchEntire(cleanLine) else null
            val takenMatch = if (gaveMatch == null && forMeMatch == null && onMeMatch == null) takenRegex.matchEntire(cleanLine) else null

            when {
                gaveMatch != null -> {
                    val fromP = gaveMatch.groupValues[1].trim()
                    val toP = gaveMatch.groupValues[2].trim()
                    val amtMinor = MoneyMath.parseToMinor(gaveMatch.groupValues[3]) ?: 0L
                    if (amtMinor > 0L) {
                        val relation = inferRelationBetweenParties(fromP, toP, ownerNames)
                        val txType = when (relation) {
                            OwnerReportRelation.FOR_ME -> TransactionType.COLLECTION
                            OwnerReportRelation.ON_ME -> TransactionType.EXPENSE
                            OwnerReportRelation.TAKEN -> TransactionType.COLLECTION
                            OwnerReportRelation.THIRD_PARTY -> TransactionType.INTERNAL_TRANSFER
                        }
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = fromP,
                                toParty = toP,
                                description = rawLine,
                                amountMinor = amtMinor,
                                currency = currency,
                                ownerRelation = relation,
                                suggestedScope = scope,
                                suggestedTxType = txType
                            )
                        )
                    } else {
                        unclear.add(rawLine)
                    }
                }
                forMeMatch != null -> {
                    val party = forMeMatch.groupValues[1].trim()
                    val amtMinor = MoneyMath.parseToMinor(forMeMatch.groupValues[2]) ?: 0L
                    if (amtMinor > 0L) {
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = party,
                                toParty = "المالك / أنا",
                                description = rawLine,
                                amountMinor = amtMinor,
                                currency = currency,
                                ownerRelation = OwnerReportRelation.FOR_ME,
                                suggestedScope = scope,
                                suggestedTxType = TransactionType.COLLECTION
                            )
                        )
                    } else unclear.add(rawLine)
                }
                onMeMatch != null -> {
                    val party = onMeMatch.groupValues[1].trim()
                    val amtMinor = MoneyMath.parseToMinor(onMeMatch.groupValues[2]) ?: 0L
                    if (amtMinor > 0L) {
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = "المالك / أنا",
                                toParty = party,
                                description = rawLine,
                                amountMinor = amtMinor,
                                currency = currency,
                                ownerRelation = OwnerReportRelation.ON_ME,
                                suggestedScope = scope,
                                suggestedTxType = TransactionType.EXPENSE
                            )
                        )
                    } else unclear.add(rawLine)
                }
                takenMatch != null -> {
                    val party = takenMatch.groupValues[1].trim()
                    val amtMinor = MoneyMath.parseToMinor(takenMatch.groupValues[2]) ?: 0L
                    if (amtMinor > 0L) {
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = party,
                                toParty = "المالك / أنا",
                                description = rawLine,
                                amountMinor = amtMinor,
                                currency = currency,
                                ownerRelation = OwnerReportRelation.TAKEN,
                                suggestedScope = scope,
                                suggestedTxType = TransactionType.COLLECTION
                            )
                        )
                    } else unclear.add(rawLine)
                }
                else -> {
                    // Check CSV / pipe delimited row with numeric amount
                    val parts = cleanLine.split('|', ';').map { it.trim() }.filter { it.isNotBlank() }
                    val numMatch = fallbackAmountRegex.find(cleanLine)
                    val amtMinor = numMatch?.let { MoneyMath.parseToMinor(it.groupValues[1]) } ?: 0L
                    if (parts.size >= 2 && amtMinor > 0L) {
                        val relation = when {
                            cleanLine.contains("عليا") || cleanLine.contains("مصروف") || cleanLine.contains("دفع") -> OwnerReportRelation.ON_ME
                            cleanLine.contains("ليا") || cleanLine.contains("إيراد") || cleanLine.contains("تحصيل") -> OwnerReportRelation.FOR_ME
                            cleanLine.contains("واخد") || cleanLine.contains("استلام") -> OwnerReportRelation.TAKEN
                            else -> OwnerReportRelation.THIRD_PARTY
                        }
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = parts.first(),
                                toParty = parts.getOrNull(1) ?: "المالك / أنا",
                                description = rawLine,
                                amountMinor = amtMinor,
                                currency = currency,
                                ownerRelation = relation,
                                suggestedScope = scope,
                                suggestedTxType = if (relation == OwnerReportRelation.ON_ME) TransactionType.EXPENSE else TransactionType.INCOME
                            )
                        )
                    } else {
                        unclear.add(rawLine)
                    }
                }
            }
        }

        return buildAnalysisResult(
            sourceFileName = fileName,
            sourceMimeType = mimeType,
            ownerNames = ownerNames,
            executiveSummaryAr = "",
            entries = entries,
            missingOrUnclearLines = unclear
        )
    }

    private fun inferRelationBetweenParties(
        fromParty: String,
        toParty: String,
        ownerNames: List<String>
    ): OwnerReportRelation {
        val fromN = normalizeArabic(fromParty)
        val toN = normalizeArabic(toParty)
        val isOwnerFrom = ownerAliasTokens.any { fromN == normalizeArabic(it) || fromN.contains(normalizeArabic(it)) } ||
            ownerNames.any { it.isNotBlank() && fromN.contains(normalizeArabic(it)) }
        val isOwnerTo = ownerAliasTokens.any { toN == normalizeArabic(it) || toN.contains(normalizeArabic(it)) } ||
            ownerNames.any { it.isNotBlank() && toN.contains(normalizeArabic(it)) }

        return when {
            isOwnerTo && !isOwnerFrom -> OwnerReportRelation.TAKEN
            isOwnerFrom && !isOwnerTo -> OwnerReportRelation.ON_ME
            else -> OwnerReportRelation.THIRD_PARTY
        }
    }

    fun filterEntries(
        entries: List<ReportExtractedEntry>,
        selectedRelation: OwnerReportRelation?,
        selectedParty: String?,
        searchQuery: String
    ): List<ReportExtractedEntry> {
        val q = normalizeArabic(searchQuery)
        return entries.filter { e ->
            val matchRel = selectedRelation == null || e.ownerRelation == selectedRelation
            val matchParty = selectedParty.isNullOrBlank() ||
                e.fromParty.contains(selectedParty, ignoreCase = true) ||
                e.toParty.contains(selectedParty, ignoreCase = true)
            val matchQuery = q.isBlank() ||
                normalizeArabic(e.description).contains(q) ||
                normalizeArabic(e.fromParty).contains(q) ||
                normalizeArabic(e.toParty).contains(q) ||
                normalizeArabic(e.notes).contains(q)
            matchRel && matchParty && matchQuery
        }
    }

    fun matchesAccountTransaction(tx: TransactionRecord, filter: AccountReportFilter): Boolean {
        val party = filter.selectedParty?.trim()
        val matchParty = party.isNullOrBlank() ||
            tx.description.contains(party, ignoreCase = true) ||
            (tx.contactName?.contains(party, ignoreCase = true) == true) ||
            tx.accountName.contains(party, ignoreCase = true) ||
            (tx.projectName?.contains(party, ignoreCase = true) == true) ||
            (tx.notes?.contains(party, ignoreCase = true) == true)

        val parsedType = TransactionType.safeValueOf(tx.txType)
        val matchRelation = when (filter.selectedRelation) {
            null -> true
            OwnerReportRelation.FOR_ME -> parsedType.isOperationalIncome || parsedType == TransactionType.COLLECTION || parsedType == TransactionType.CUSTOMER_PAYMENT
            OwnerReportRelation.ON_ME -> parsedType.isOperationalExpense || parsedType == TransactionType.SUPPLIER_PAYMENT || parsedType == TransactionType.LOAN_REPAYMENT
            OwnerReportRelation.TAKEN -> parsedType == TransactionType.COLLECTION || parsedType == TransactionType.LOAN_RECEIVED || parsedType == TransactionType.OWNER_WITHDRAWAL || parsedType == TransactionType.INCOME
            OwnerReportRelation.THIRD_PARTY -> true
        }

        val matchKeywords = if (!party.isNullOrBlank() || filter.queryKeywords.isEmpty()) {
            true
        } else {
            val haystack = normalizeArabic(
                "${tx.description} ${tx.category} ${tx.contactName.orEmpty()} ${tx.accountName} ${tx.projectName.orEmpty()} ${tx.notes.orEmpty()}"
            )
            filter.queryKeywords.any { kw ->
                val nKw = normalizeArabic(kw)
                nKw.length >= 2 && haystack.contains(nKw)
            }
        }

        return matchParty && matchRelation && matchKeywords
    }

    fun matchesAccountLiability(liability: LiabilityRecord, filter: AccountReportFilter): Boolean {
        val party = filter.selectedParty?.trim()
        val matchParty = party.isNullOrBlank() ||
            liability.title.contains(party, ignoreCase = true) ||
            liability.creditorName.contains(party, ignoreCase = true) ||
            (liability.notes?.contains(party, ignoreCase = true) == true)

        val matchKeywords = if (!party.isNullOrBlank() || filter.queryKeywords.isEmpty()) {
            true
        } else {
            val haystack = normalizeArabic("${liability.title} ${liability.creditorName} ${liability.notes.orEmpty()}")
            filter.queryKeywords.any { kw ->
                val nKw = normalizeArabic(kw)
                nKw.length >= 2 && haystack.contains(nKw)
            }
        }

        return matchParty && matchKeywords
    }

    fun matchesAccountContact(contact: ContactRecord, filter: AccountReportFilter): Boolean {
        val party = filter.selectedParty?.trim()
        if (!party.isNullOrBlank()) {
            return contact.name.contains(party, ignoreCase = true) ||
                (contact.notes?.contains(party, ignoreCase = true) == true)
        }
        if (filter.queryKeywords.isEmpty()) return true
        val haystack = normalizeArabic("${contact.name} ${contact.notes.orEmpty()}")
        return filter.queryKeywords.any { kw ->
            val nKw = normalizeArabic(kw)
            nKw.length >= 2 && haystack.contains(nKw)
        }
    }

    private fun normalizeArabic(text: String): String {
        return text.trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .replace(Regex("""[\u064B-\u065F\u0670]"""), "")
    }

    private fun convertArabicDigits(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> out.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> out.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
