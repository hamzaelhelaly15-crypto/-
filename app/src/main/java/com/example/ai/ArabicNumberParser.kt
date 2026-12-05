package com.example.ai

import com.example.core.MoneyMath
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Parses both numeric amounts (Arabic-Indic and Western digits, including "5 آلاف")
 * and spoken Arabic / Egyptian colloquial number phrases (e.g. "خمسة", "خمسين", "خمسمية", "ألفين ونص")
 * into minor currency units (piasters/cents).
 */
object ArabicNumberParser {

    private val DIGIT_WITH_MULTIPLIER_REGEX = Regex(
        """(\d+(?:[.,]\d{1,2})?)\s*(الفين|ألفين|الاف|آلاف|الف|ألف|مليونين|ملايين|مليون)?"""
    )

    private val unitsMap = mapOf(
        "صفر" to 0L,
        "واحد" to 1L, "واحده" to 1L,
        "اتنين" to 2L, "اثنين" to 2L, "اثنان" to 2L, "ثنتين" to 2L,
        "تلاته" to 3L, "ثلاثه" to 3L, "تلات" to 3L, "ثلاث" to 3L, "تلت" to 3L,
        "اربعه" to 4L, "اربع" to 4L,
        "خمسه" to 5L, "خمس" to 5L,
        "سته" to 6L, "ست" to 6L,
        "سبعه" to 7L, "سبع" to 7L,
        "تمانيه" to 8L, "ثمانيه" to 8L, "تمن" to 8L, "ثمان" to 8L,
        "تسعه" to 9L, "تسع" to 9L,
        "عشره" to 10L, "عشر" to 10L
    )

    private val teensMap = mapOf(
        "حداشر" to 11L, "احداشر" to 11L,
        "اتناشر" to 12L, "اثناشر" to 12L,
        "تلتاشر" to 13L, "ثلاثتاشر" to 13L, "تلاتاشر" to 13L,
        "اربعتاشر" to 14L,
        "خمستاشر" to 15L,
        "ستاشر" to 16L,
        "سبعتاشر" to 17L,
        "تمنتاشر" to 18L, "ثمنتاشر" to 18L,
        "تسعتاشر" to 19L
    )

    private val tensMap = mapOf(
        "عشرين" to 20L, "عشرون" to 20L,
        "تلاتين" to 30L, "ثلاثين" to 30L, "ثلاثون" to 30L,
        "اربعين" to 40L, "اربعون" to 40L,
        "خمسين" to 50L, "خمسون" to 50L,
        "ستين" to 60L, "ستون" to 60L,
        "سبعين" to 70L, "سبعون" to 70L,
        "تمانين" to 80L, "ثمانين" to 80L, "ثمانون" to 80L,
        "تسعين" to 90L, "تسعون" to 90L
    )

    private val hundredsMap = mapOf(
        "ميه" to 100L, "مائه" to 100L, "مئه" to 100L, "ميت" to 100L,
        "ميتين" to 200L, "مائتين" to 200L, "مائتان" to 200L, "متين" to 200L,
        "تلتميه" to 300L, "تلتميت" to 300L, "ثلاثمائه" to 300L, "ثلاثميه" to 300L, "تلتمائه" to 300L,
        "ربعميه" to 400L, "ربعميت" to 400L, "اربعمائه" to 400L, "اربعميه" to 400L,
        "خمسميه" to 500L, "خمسميت" to 500L, "خمسمائه" to 500L,
        "ستميه" to 600L, "ستميت" to 600L, "ستمائه" to 600L,
        "سبعميه" to 700L, "سبعميت" to 700L, "سبعمائه" to 700L,
        "تمنميه" to 800L, "تمنميت" to 800L, "ثمانمائه" to 800L, "ثمنميه" to 800L, "تمانميه" to 800L,
        "تسعميه" to 900L, "تسعميت" to 900L, "تسعمائه" to 900L
    )

    fun extractAmountMinor(rawText: String): Long? {
        val cleaned = normalizeDigits(rawText)
            .replace(",", "")
            .replace("٬", "")
            .replace('٫', '.')

        // 1. Try numeric digits first (with optional spoken multiplier like "5 آلاف" or "2 مليون")
        val digitMatch = DIGIT_WITH_MULTIPLIER_REGEX.find(cleaned)
        if (digitMatch != null) {
            val baseStr = digitMatch.groupValues[1].replace(',', '.')
            val baseVal = baseStr.toDoubleOrNull()
            if (baseVal != null && baseVal > 0.0) {
                val multWord = normalizeArabic(digitMatch.groupValues[2])
                val multiplier = when (multWord) {
                    "الف", "الاف" -> 1_000.0
                    "الفين" -> 2_000.0
                    "مليون", "ملايين" -> 1_000_000.0
                    "مليونين" -> 2_000_000.0
                    else -> 1.0
                }
                val finalMinor = (baseVal * multiplier * 100.0).roundToLong()
                if (finalMinor > 0L) return finalMinor
            }
            val parsedDirect = MoneyMath.parseToMinor(baseStr)
            if (parsedDirect != null && parsedDirect > 0L) return parsedDirect
        }

        // 2. Fallback to Arabic spoken number words
        return parseSpokenArabicNumberMinor(rawText)
    }

    fun parseSpokenArabicNumberMinor(rawText: String): Long? {
        val norm = normalizeArabic(normalizeDigits(rawText))
        if (norm.isBlank()) return null

        val rawTokens = norm
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }

        // Split leading conjunction "و" when attached to a number word (e.g. "وخمسين" -> "خمسين")
        val tokens = rawTokens.map { tok ->
            if (tok.startsWith("و") && tok.length > 2) {
                val stripped = tok.drop(1)
                if (isNumberToken(stripped) || stripped in setOf("نص", "نصف", "ربع", "تلت", "ثلث")) stripped else tok
            } else tok
        }

        var totalUnits = 0L
        var currentGroup = 0L
        var extraMinor = 0L
        var foundAnyNumber = false
        var lastMultiplier = 1L

        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            when {
                // Compound formal teens like "احد عشر", "خمسة عشر"
                i + 1 < tokens.size && unitsMap.containsKey(tok) && tokens[i + 1] in setOf("عشر", "عشره") -> {
                    val unitVal = unitsMap[tok] ?: 0L
                    if (unitVal in 1L..9L) {
                        currentGroup += (10L + unitVal)
                        foundAnyNumber = true
                        i += 2
                        continue
                    }
                }

                teensMap.containsKey(tok) -> {
                    currentGroup += teensMap.getValue(tok)
                    foundAnyNumber = true
                }

                tensMap.containsKey(tok) -> {
                    currentGroup += tensMap.getValue(tok)
                    foundAnyNumber = true
                }

                hundredsMap.containsKey(tok) -> {
                    currentGroup += hundredsMap.getValue(tok)
                    foundAnyNumber = true
                }

                unitsMap.containsKey(tok) -> {
                    val u = unitsMap.getValue(tok)
                    // Check if followed by "ميه/مائة" (e.g., "خمس ميه")
                    if (i + 1 < tokens.size && tokens[i + 1] in setOf("ميه", "مائه", "مئه", "ميت")) {
                        currentGroup += u * 100L
                        foundAnyNumber = true
                        i += 2
                        continue
                    }
                    currentGroup += u
                    foundAnyNumber = true
                }

                tok == "الفين" -> {
                    totalUnits += 2_000L
                    currentGroup = 0L
                    lastMultiplier = 1_000L
                    foundAnyNumber = true
                }

                tok == "الف" || tok == "الاف" -> {
                    val mult = if (currentGroup > 0L) currentGroup else 1L
                    totalUnits += mult * 1_000L
                    currentGroup = 0L
                    lastMultiplier = 1_000L
                    foundAnyNumber = true
                }

                tok == "مليونين" -> {
                    totalUnits += 2_000_000L
                    currentGroup = 0L
                    lastMultiplier = 1_000_000L
                    foundAnyNumber = true
                }

                tok == "مليون" || tok == "ملايين" -> {
                    val mult = if (currentGroup > 0L) currentGroup else 1L
                    totalUnits += mult * 1_000_000L
                    currentGroup = 0L
                    lastMultiplier = 1_000_000L
                    foundAnyNumber = true
                }

                foundAnyNumber && (tok == "نص" || tok == "نصف") -> {
                    if (lastMultiplier >= 1_000L && currentGroup == 0L) {
                        totalUnits += lastMultiplier / 2L
                    } else {
                        extraMinor += 50L
                    }
                }

                foundAnyNumber && tok == "ربع" -> {
                    if (lastMultiplier >= 1_000L && currentGroup == 0L) {
                        totalUnits += lastMultiplier / 4L
                    } else {
                        extraMinor += 25L
                    }
                }

                else -> {
                    // Reset lastMultiplier when a non-numeric word interrupts unless it's currency/connector
                    if (tok !in setOf("و", "جنيه", "جنيهات", "جنيها", "دولار", "ريال", "مصري", "مصرى")) {
                        lastMultiplier = 1L
                    }
                }
            }
            i++
        }

        if (!foundAnyNumber) return null
        val totalMinor = (totalUnits + currentGroup) * 100L + extraMinor
        return totalMinor.takeIf { it > 0L }
    }

    fun isStandaloneNumberWord(token: String): Boolean {
        val norm = normalizeArabic(normalizeDigits(token))
        if (norm.isBlank()) return false
        val stripped = if (norm.startsWith("و") && norm.length > 2) norm.drop(1) else norm
        return isNumberToken(norm) || isNumberToken(stripped) || stripped in setOf("نص", "نصف", "ربع")
    }

    private fun isNumberToken(tok: String): Boolean =
        unitsMap.containsKey(tok) ||
            teensMap.containsKey(tok) ||
            tensMap.containsKey(tok) ||
            hundredsMap.containsKey(tok) ||
            tok in setOf("الف", "الاف", "الفين", "مليون", "ملايين", "مليونين")

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(
                when (ch) {
                    in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                    in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun normalizeArabic(input: String): String {
        return input
            .lowercase(Locale("ar"))
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("""[\u064B-\u065F\u0670]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
