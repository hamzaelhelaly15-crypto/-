package com.example.ai

import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityRecord
import com.example.data.model.SettlementLineItem
import com.example.data.model.SettlementStatementRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import java.util.Locale
import java.util.UUID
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
        val lines = preprocessReportLines(rawText)

        val entries = mutableListOf<ReportExtractedEntry>()
        val unclear = mutableListOf<String>()

        val gaveRegex = Regex("""^(.+?)\s+(?:ادى|أدى|اعطى|أعطى|دفع\s+ل|دفع\s+إلى|دفع\s+الى|سلم|سلّم|حول\s+ل|حوّل\s+ل)\s+(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:\.\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val forMeRegex = Regex("""^(?:ليا|لي|لنا|مستحق\s+لي|عند)\s+(?:عند|على|من)?\s*(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:\.\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val onMeRegex = Regex("""^(?:عليا|علي|عليّ|علينا|مستحق\s+علي|مطلوب\s+مني)\s+(?:ل|لـ|إلى|الى)?\s*(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:\.\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")
        val takenRegex = Regex("""^(?:واخد|اخدت|أخذت|استلمت|قبضت|حصلت)\s+(?:من\s+)?(.+?)(?:\s+مبلغ|\s+بقيمة|\s*[:\-|])?\s+(\d+(?:\.\d{1,2})?)\s*(?:جنيه|ج\.م|ج|دولار|ريال)?.*$""")

        var sectionRelation: OwnerReportRelation? = null
        var inSummarySection = false
        var inIndependentSection = false
        val independentNotes = mutableListOf<String>()

        lines.forEach { rawLine ->
            val cleanLine = normalizeReportLineNumbers(rawLine)
            val normLine = normalizeArabic(cleanLine)

            // Detect header metadata lines in official administrative reports before sections start
            val isDocumentMetaLine = sectionRelation == null && !inIndependentSection && (
                normLine.startsWith("المشغل:") ||
                    normLine.startsWith("كود النموذج") ||
                    normLine.startsWith("تقرير مالي رسمي") ||
                    normLine.startsWith("official administrative") ||
                    normLine.startsWith("تاريخ التقرير") ||
                    normLine.startsWith("رقم التقرير") ||
                    normLine.startsWith("موضوع التقرير") ||
                    normLine.startsWith("درجه السريه") ||
                    normLine.startsWith("الاداره المعده") ||
                    normLine.startsWith("الجهه الموجه") ||
                    normLine.startsWith("الفتره المغطاه") ||
                    normLine.startsWith("طرف التسويه") ||
                    normLine.startsWith("نموذج تقرير اداري")
                )
            if (isDocumentMetaLine) {
                return@forEach
            }

            val hasOrdinalPrefix = normLine.startsWith("اولا") || normLine.startsWith("ثانيا") ||
                normLine.startsWith("ثالثا") || normLine.startsWith("رابعا") ||
                normLine.startsWith("خامسا") || normLine.startsWith("سادسا")

            // 1. Summary / Net Difference / Recommendations / Approvals sections (never double-count as entries)
            val isSummaryOrClosingHeader = normLine.contains("الملخص التنفيذي") ||
                (normLine.contains("الخلاصه") && normLine.contains("الفرق")) ||
                normLine.contains("الحساب النهائي") ||
                normLine.contains("التوصيات المحاسبيه") ||
                normLine.contains("اعتماد الاداره") ||
                ((normLine.startsWith("ثالثا") || normLine.startsWith("رابعا") || normLine.startsWith("سادسا")) &&
                    !normLine.contains("كشف العمولات") &&
                    !normLine.contains("كشف المسحوبات") &&
                    !normLine.contains("حساب مستقل"))

            // 2. Excluded / Independent sub-account section (e.g., "خامساً: بيان حساب عمولة الكانتين الألمانية (حساب مستقل)")
            val isIndependentAccountHeader = normLine.contains("حساب مستقل") ||
                normLine.contains("بيان حساب عموله") ||
                (normLine.startsWith("خامسا") && !normLine.contains("عمولات مستحقه"))

            // 3. Credits / Commissions section (FOR_ME)
            val isCreditSectionHeader = (normLine.contains("كشف العمولات") ||
                normLine.contains("العمولات المستحقه") ||
                normLine.contains("المستحقات لنا") ||
                (normLine.startsWith("اولا") && !normLine.contains("ملخص"))) &&
                (!hasCurrencyAmount(cleanLine) || hasOrdinalPrefix)

            // 4. Debits / Deductions section (ON_ME)
            val isDebitSectionHeader = (normLine.contains("كشف المسحوبات") ||
                normLine.contains("السلف والمصروفات") ||
                normLine.contains("المستحق علينا") ||
                (normLine.startsWith("ثانيا") && !normLine.contains("كشف العمولات") && !normLine.contains("ملخص"))) &&
                (!hasCurrencyAmount(cleanLine) || hasOrdinalPrefix)

            when {
                isSummaryOrClosingHeader -> {
                    inSummarySection = true
                    inIndependentSection = false
                    sectionRelation = null
                    return@forEach
                }
                isIndependentAccountHeader -> {
                    inSummarySection = false
                    inIndependentSection = true
                    sectionRelation = null
                    return@forEach
                }
                isCreditSectionHeader -> {
                    sectionRelation = OwnerReportRelation.FOR_ME
                    inSummarySection = false
                    inIndependentSection = false
                    return@forEach
                }
                isDebitSectionHeader -> {
                    sectionRelation = OwnerReportRelation.ON_ME
                    inSummarySection = false
                    inIndependentSection = false
                    return@forEach
                }
            }

            // Skip column header rows or total/summary rows so totals aren't double-counted
            val isTableHeader = (normLine.contains("الفتره الزمنيه") && normLine.contains("قيمه العموله")) ||
                (normLine.contains("التصنيف") && normLine.contains("البيان") && normLine.contains("القيمه")) ||
                (normLine.contains("البند الختامي") && normLine.contains("التوضيح المحاسبي")) ||
                (normLine.contains("البيان") && normLine.contains("التوجيه المحاسبي")) ||
                (normLine.contains("معد التقرير") && normLine.contains("مراجعه اداره الحسابات")) ||
                normLine.startsWith("نموذج تقرير اداري") ||
                (cleanLine.startsWith("===") || (normLine.contains("المبلغ") && !hasCurrencyAmount(cleanLine) && extractLineAmountMinor(cleanLine) == null))

            if (inIndependentSection) {
                if (!isTableHeader && cleanLine.length >= 6) {
                    independentNotes.add("حساب مستقل (مستبعد من الخصم): $cleanLine")
                }
                return@forEach
            }

            val isSummaryRow = inSummarySection ||
                rawLine.trimStart().startsWith("—") ||
                normLine.startsWith("اجمالي العمولات") ||
                normLine.startsWith("اجمالي المسحوبات") ||
                normLine.startsWith("اجمالي المبالغ") ||
                normLine.startsWith("الفرق /") ||
                normLine.startsWith("صافي الحساب") ||
                normLine.startsWith("المجموع") ||
                normLine.startsWith("تم استبعاد هذا المبلغ")
            if (isTableHeader || isSummaryRow) {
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
                    // Check CSV / pipe delimited row OR free-form / sectioned Arabic row
                    val parts = cleanLine.split('|', ';').map { it.trim() }.filter { it.isNotBlank() }
                    val amtMinor = extractLineAmountMinor(cleanLine) ?: 0L

                    val hasExplicitOnMe = normLine.contains("عليا") || normLine.contains("علينا") || normLine.contains("عليّ")
                    val hasExplicitForMe = normLine.contains("ليا") || normLine.contains("لينا") || normLine.contains("مستحق لي") || normLine.contains("لي عند")

                    val activeSection = sectionRelation
                    val relation = when {
                        hasExplicitOnMe -> OwnerReportRelation.ON_ME
                        hasExplicitForMe -> OwnerReportRelation.FOR_ME
                        activeSection != null -> activeSection
                        normLine.contains("مصروف") || normLine.contains("سحب") || normLine.contains("مسحوبات") ||
                            normLine.contains("سلف") || normLine.contains("عهده") || normLine.contains("دفع") ||
                            normLine.contains("تصفيه") || normLine.contains("مطلوب") || normLine.contains("له عندي") -> OwnerReportRelation.ON_ME
                        normLine.contains("عموله") || normLine.contains("عمولات") || normLine.contains("ايراد") ||
                            normLine.contains("تحصيل") || normLine.contains("مستحق ل") -> OwnerReportRelation.FOR_ME
                        normLine.contains("واخد") || normLine.contains("اخدت") || normLine.contains("استلام") ||
                            normLine.contains("استلمت") || normLine.contains("قبضت") -> OwnerReportRelation.TAKEN
                        else -> OwnerReportRelation.THIRD_PARTY
                    }

                    if (amtMinor > 0L && (parts.size >= 2 || relation != OwnerReportRelation.THIRD_PARTY || cleanLine.split(' ').size >= 2)) {
                        val inferredFrom = when {
                            parts.size >= 2 -> parts.first()
                            relation == OwnerReportRelation.ON_ME -> "المالك / أنا"
                            else -> extractPartyFallback(cleanLine)
                        }
                        val inferredTo = when {
                            parts.size >= 2 -> parts.getOrNull(1) ?: "المالك / أنا"
                            relation == OwnerReportRelation.ON_ME -> extractPartyFallback(cleanLine)
                            else -> "المالك / أنا"
                        }
                        entries.add(
                            ReportExtractedEntry(
                                fromParty = inferredFrom,
                                toParty = inferredTo,
                                description = cleanRowDescription(rawLine),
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

        val allMissingOrNotes = (independentNotes + unclear).distinct()
        return buildAnalysisResult(
            sourceFileName = fileName,
            sourceMimeType = mimeType,
            ownerNames = ownerNames,
            executiveSummaryAr = "",
            entries = entries,
            missingOrUnclearLines = allMissingOrNotes
        )
    }

    private fun preprocessReportLines(rawText: String): List<String> {
        val rawLines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // If user pasted a flattened/glued table (newlines stripped), re-split at section headers and numbered rows
        val expanded = mutableListOf<String>()
        rawLines.forEach { line ->
            if (line.length > 120 && (
                    line.contains("ثانياً:") || line.contains("ثالثاً:") || line.contains("رابعاً:") ||
                        line.contains("خامساً:") || line.contains("سادساً:") || line.contains("—") ||
                        line.contains("ج.م") || line.contains("جنيه")
                    )
            ) {
                val splitReady = line
                    .replace(Regex("""(?<=\S)\s*(?=(?:أولاً|اولاً|ثانياً|ثانيا|ثالثاً|ثالثا|رابعاً|رابعا|خامساً|خامسا|سادساً|سادسا)\s*:)"""), "\n")
                    .replace(Regex("""(?<=\S)(?=—\s*إجمالي)"""), "\n")
                    .replace(Regex("""(?<=ج\.م|جنيه)\s*(?=\d{1,2}[\p{L}])"""), "\n")
                    .replace(Regex("""(?<=[\p{L})])\s*(?=\d{1,2}(?:يناير|فبراير|مارس|أبريل|مايو|يونيو|يوليو|أغسطس|سبتمبر|أكتوبر|نوفمبر|ديسمبر|مسحوبات|مصروفات|سلف|عهد|عمولات))"""), "\n")
                    .replace(Regex("""(?<=\S)(?=البيان والملاحظات\s*1)"""), "\n")
                    .replace(Regex("""(?<=\S)(?=القيمة \(ج\.م\)\s*1)"""), "\n")
                    .replace(Regex("""(?<=\S)(?=حالة وتوجيه البند\s*1)"""), "\n")
                splitReady.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { expanded.add(it) }
            } else {
                expanded.add(line)
            }
        }
        return expanded
    }

    private fun normalizeReportLineNumbers(rawLine: String): String {
        val withWestern = convertArabicDigits(rawLine)
            .replace('٫', '.')
            .replace('،', ' ')
        // Remove thousands separators like 7,000 or 42,950.50 WITHOUT breaking decimals
        val noThousands = withWestern.replace(Regex("""(?<=\d),(?=\d{3}(?!\d))"""), "")
        return noThousands
            .replace(',', '.')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun hasCurrencyAmount(cleanLine: String): Boolean =
        CURRENCY_AMOUNT_REGEX.containsMatchIn(cleanLine)

    private fun extractLineAmountMinor(cleanLine: String): Long? {
        // Strip parenthetical explanations like "(على أساس 14,000 ج.م شهرياً)" or "(19 × 350 ج.م)" so line total wins
        val withoutParens = cleanLine.replace(Regex("""\([^)]*\)"""), " ").replace(Regex("""\s+"""), " ").trim()
        val currencyMatches = CURRENCY_AMOUNT_REGEX.findAll(withoutParens).toList()
        if (currencyMatches.isNotEmpty()) {
            // If a line says "من أصل عهدة 20000 ج.م ... 4000 ج.م", prefer the last currency amount outside parens
            val picked = currencyMatches.last()
            val minor = MoneyMath.parseToMinor(picked.groupValues[1])
            if (minor != null && minor > 0L) return minor
        }
        val anyCurrencyMatches = CURRENCY_AMOUNT_REGEX.findAll(cleanLine).toList()
        if (anyCurrencyMatches.isNotEmpty()) {
            val minor = MoneyMath.parseToMinor(anyCurrencyMatches.last().groupValues[1])
            if (minor != null && minor > 0L) return minor
        }
        val fallbackNum = Regex("""(\d+(?:\.\d{1,2})?)""").findAll(withoutParens).lastOrNull()
            ?: Regex("""(\d+(?:\.\d{1,2})?)""").find(cleanLine)
        return fallbackNum?.let { MoneyMath.parseToMinor(it.groupValues[1]) }
            ?: ArabicNumberParser.extractAmountMinor(cleanLine)
    }

    private fun cleanRowDescription(rawLine: String): String {
        val cleaned = rawLine
            .replace(Regex("""^\d{1,2}(?=[\p{L}])"""), "$0 ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned
    }

    fun parseSettlementFromText(
        rawText: String,
        partyName: String = "كشف العمولات والتسوية",
        title: String = "كشف حساب وتسوية (لنا وعلينا)",
        scope: FinancialScope = FinancialScope.COMPANY
    ): SettlementStatementRecord {
        val detectedParty = Regex("""(?:طرف التسوية(?:\s*/\s*المعني)?|العميل|الجهة)\s*[:：]\s*([^\n|]+)""")
            .find(rawText)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length >= 2 }
        val resolvedParty = when {
            partyName.isNotBlank() && partyName != "كشف العمولات والتسوية" -> partyName
            detectedParty != null -> detectedParty
            else -> partyName
        }
        val analysis = parseTextReportOffline(
            fileName = title,
            mimeType = "text/plain",
            rawText = rawText
        )
        return toSettlementStatement(
            analysis = analysis,
            partyName = resolvedParty,
            title = title,
            scope = scope
        )
    }

    fun toSettlementStatement(
        analysis: ReportAnalysisResult,
        partyName: String = "",
        title: String = "",
        scope: FinancialScope = FinancialScope.COMPANY
    ): SettlementStatementRecord {
        val resolvedParty = partyName.trim().ifBlank {
            analysis.partySummaries.firstOrNull()?.partyName?.takeIf { it.isNotBlank() && it != "جهة أخرى" }
                ?: analysis.sourceFileName.substringBeforeLast('.').ifBlank { "عميل / جهة تسوية" }
        }
        val resolvedTitle = title.trim().ifBlank {
            "كشف حساب وتسوية — $resolvedParty"
        }

        fun splitCategoryAndDesc(rawDesc: String, defaultCat: String): Pair<String, String> {
            val clean = rawDesc
                .replace(Regex("""^\d{1,2}\s*"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (clean.contains("|")) {
                val segs = clean.split('|').map { it.trim() }.filter { it.isNotBlank() }
                    .let { if (it.firstOrNull()?.matches(Regex("""^\d{1,2}$""")) == true) it.drop(1) else it }
                if (segs.size >= 2) {
                    val cat = segs.first()
                    val descParts = segs.drop(1).filter { !it.matches(Regex("""^\d[\d,.\s]*(?:ج\.م|جنيه|EGP|USD|SAR)?$""")) }
                    return cat to descParts.joinToString(" — ").ifBlank { segs.getOrElse(1) { cat } }
                }
            }
            val knownCategories = listOf(
                "مسحوبات سابقة", "مصروفات تشغيلية", "سلف وعهد", "عمولات مستحقة",
                "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
            )
            val matchedKnown = knownCategories.firstOrNull { clean.startsWith(it) }
            if (matchedKnown != null) {
                if (matchedKnown in listOf("مسحوبات سابقة", "مصروفات تشغيلية", "سلف وعهد", "عمولات مستحقة")) {
                    val rest = clean.removePrefix(matchedKnown).trim()
                    return matchedKnown to rest.ifBlank { matchedKnown }
                } else {
                    val monthPeriodMatch = Regex("""^([^\s]+\s+\d{4}(?:\s*\([^)]+\))?)\s*(.*)$""").find(clean)
                    if (monthPeriodMatch != null) {
                        val period = monthPeriodMatch.groupValues[1].trim()
                        val rest = monthPeriodMatch.groupValues[2].trim()
                        return period to rest.ifBlank { period }
                    }
                }
            }
            return defaultCat to clean
        }

        val credits = analysis.entries
            .filter { it.ownerRelation == OwnerReportRelation.FOR_ME || it.ownerRelation == OwnerReportRelation.TAKEN }
            .mapIndexed { idx, entry ->
                val (cat, desc) = splitCategoryAndDesc(entry.description, "مستحق ${idx + 1}")
                SettlementLineItem(
                    id = "cr_${idx + 1}_${UUID.randomUUID().toString().take(6)}",
                    categoryOrPeriod = cat,
                    description = desc,
                    amountMinor = entry.amountMinor,
                    notes = entry.notes
                )
            }

        val debits = analysis.entries
            .filter { it.ownerRelation == OwnerReportRelation.ON_ME }
            .mapIndexed { idx, entry ->
                val (cat, desc) = splitCategoryAndDesc(entry.description, "خصم / سلفة ${idx + 1}")
                SettlementLineItem(
                    id = "db_${idx + 1}_${UUID.randomUUID().toString().take(6)}",
                    categoryOrPeriod = cat,
                    description = desc,
                    amountMinor = entry.amountMinor,
                    notes = entry.notes
                )
            }

        val totalCredits = credits.sumOf { it.amountMinor }
        val totalDebits = debits.sumOf { it.amountMinor }
        val independentNotes = analysis.missingOrUnclearLines
            .filter { it.contains("حساب مستقل") || it.contains("مستبعد") }
        val cleanNotes = if (independentNotes.isNotEmpty()) {
            independentNotes.joinToString("\n").take(800)
        } else {
            ""
        }

        return SettlementStatementRecord(
            title = resolvedTitle,
            partyName = resolvedParty,
            scope = scope.name,
            currency = analysis.entries.firstOrNull()?.currency ?: "EGP",
            credits = credits,
            debits = debits,
            totalCreditsMinor = totalCredits,
            totalDebitsMinor = totalDebits,
            netBalanceMinor = totalCredits - totalDebits,
            notes = cleanNotes
        )
    }

    private val CURRENCY_AMOUNT_REGEX = Regex(
        """(\d+(?:\.\d{1,2})?)\s*(?:ج\.م|جنيهات|جنيها|جنيه|دولار|ريال|يورو|EGP|USD|SAR|EUR)"""
    )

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

    private fun extractPartyFallback(cleanLine: String): String {
        val stripped = cleanLine
            .replace(Regex("""\b(?:ليا|لي|لنا|لينا|عليا|علينا|علي|واخد|اخدت|أخذت|استلمت|قبضت|من|عند|ل|لـ|تصفية|تصفيه|حساب|مبلغ|بقيمة|جنيه|جنيها|جنيهات|دولار|ريال|مصروف|ايراد|إيراد)\b"""), " ")
            .replace(Regex("""\d+(?:[.,]\d{1,2})?"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return stripped.takeIf { it.length >= 2 }?.split(' ')?.take(3)?.joinToString(" ") ?: "جهة أخرى"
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
