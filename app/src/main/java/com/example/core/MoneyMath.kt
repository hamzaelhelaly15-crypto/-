package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Decimal-safe financial math and unit conversion engine.
 * Currency amounts are stored in Firestore as integer minor units (piastres/cents, 100 = 1.00).
 * Quantities and unit costs are stored scaled by 10_000 (0.0001 precision) to prevent rounding drift.
 */
object MoneyMath {
    const val CURRENCY_SCALE = 100L
    const val QTY_SCALE = 10_000L
    const val BPS_SCALE = 10_000L

    private val bd100 = BigDecimal(CURRENCY_SCALE)
    private val bd10000 = BigDecimal(QTY_SCALE)

    private val latinSymbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    fun parseToMinor(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            BigDecimal(cleaned)
                .multiply(bd100)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun parseToScaled(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            BigDecimal(cleaned)
                .multiply(bd10000)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun parsePercentToBps(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("%", "")
        if (cleaned.isEmpty()) return null
        return try {
            BigDecimal(cleaned)
                .multiply(bd100)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorToBigDecimal(minor: Long): BigDecimal =
        BigDecimal(minor).divide(bd100, 2, RoundingMode.HALF_UP)

    fun bigDecimalToMinor(value: BigDecimal): Long =
        value.multiply(bd100).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun scaledToBigDecimal(scaled: Long): BigDecimal =
        BigDecimal(scaled).divide(bd10000, 4, RoundingMode.HALF_UP)

    fun bigDecimalToScaled(value: BigDecimal): Long =
        value.multiply(bd10000).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun convertToEgpMinor(amountMinor: Long, exchangeRateScaled: Long): Long {
        if (exchangeRateScaled == QTY_SCALE) return amountMinor
        val amountBd = minorToBigDecimal(amountMinor)
        val rateBd = scaledToBigDecimal(exchangeRateScaled)
        return bigDecimalToMinor(amountBd.multiply(rateBd))
    }

    fun computeWeightedAverageCostMilliMinor(
        existingQtyScaled: Long,
        existingAvgMilliMinor: Long,
        addedQtyScaled: Long,
        addedUnitCostMilliMinor: Long
    ): Long {
        if (addedQtyScaled <= 0L) return existingAvgMilliMinor
        val totalQty = existingQtyScaled.coerceAtLeast(0L) + addedQtyScaled
        if (totalQty <= 0L) return addedUnitCostMilliMinor
        val existingVal = BigDecimal(existingQtyScaled.coerceAtLeast(0L)).multiply(BigDecimal(existingAvgMilliMinor))
        val addedVal = BigDecimal(addedQtyScaled).multiply(BigDecimal(addedUnitCostMilliMinor))
        return existingVal.add(addedVal)
            .divide(BigDecimal(totalQty), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    fun computeLineCostMinor(qtyScaled: Long, unitCostMilliMinor: Long): Long {
        // qtyScaled (10^4) * unitCostMilliMinor (10^4 * piastres? Wait: unitCostMilliMinor is 100 * piastres? Let's make unitCostMilliMinor = cost in minor units per 1 base unit * 100, i.e., 10_000 = 1.00 EGP!)
        // Wait: let's keep unitCostMilliMinor as scaled by 10_000 in EGP? No! Let's define clearly:
        // unitCostMilliMinor = minor units * 100 (so 1 EGP = 100 minor = 10_000 milliMinor, meaning 0.0001 EGP precision!).
        // Then line cost in minor = (qtyScaled / 10_000) * (unitCostMilliMinor / 100)
        val qty = BigDecimal(qtyScaled).divide(bd10000, 6, RoundingMode.HALF_UP)
        val unitCostMinor = BigDecimal(unitCostMilliMinor).divide(bd100, 6, RoundingMode.HALF_UP)
        return qty.multiply(unitCostMinor).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun unitPriceMinorToMilliMinor(unitPriceMinor: Long): Long = unitPriceMinor * 100L

    fun milliMinorToUnitPriceDisplay(milliMinor: Long): String {
        val egp = BigDecimal(milliMinor).divide(bd10000, 4, RoundingMode.HALF_UP)
        val df = DecimalFormat("#,##0.##", latinSymbols)
        return df.format(egp)
    }

    fun formatMoney(minor: Long, currency: String = "EGP"): String {
        val value = minorToBigDecimal(minor)
        val df = DecimalFormat("#,##0.00", latinSymbols)
        val label = currencyLabelAr(currency)
        return "${df.format(value)} $label"
    }

    fun formatMoneyPlain(minor: Long): String {
        val value = minorToBigDecimal(minor)
        val df = DecimalFormat("#,##0.00", latinSymbols)
        return df.format(value)
    }

    fun formatQty(scaled: Long): String {
        val value = scaledToBigDecimal(scaled).stripTrailingZeros()
        val df = DecimalFormat("#,##0.###", latinSymbols)
        return df.format(value)
    }

    fun formatPercentFromBps(bps: Long): String {
        val pct = BigDecimal(bps).divide(bd100, 2, RoundingMode.HALF_UP)
        val df = DecimalFormat("0.##", latinSymbols)
        return "${df.format(pct)}%"
    }

    fun computeMarginBps(revenueMinor: Long, profitMinor: Long): Long {
        if (revenueMinor <= 0L) return 0L
        return BigDecimal(profitMinor)
            .multiply(BigDecimal(BPS_SCALE))
            .divide(BigDecimal(revenueMinor), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    fun currencyLabelAr(code: String): String = when (code.uppercase(Locale.US)) {
        "EGP" -> "ج.م"
        "USD" -> "دولار"
        "EUR" -> "يورو"
        "SAR" -> "ر.س"
        "AED" -> "د.إ"
        "GBP" -> "ج.إ"
        else -> code
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "غير محدد"
        val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "غير محدد"
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }
}

enum class MeasurementUnit(val arabicLabel: String, val group: UnitGroup, val factorToGroupBase: BigDecimal) {
    GRAM("جرام", UnitGroup.WEIGHT, BigDecimal("0.001")),
    KILOGRAM("كيلوجرام", UnitGroup.WEIGHT, BigDecimal("1")),
    TON("طن", UnitGroup.WEIGHT, BigDecimal("1000")),
    MILLILITER("ملليلتر", UnitGroup.VOLUME, BigDecimal("0.001")),
    LITER("لتر", UnitGroup.VOLUME, BigDecimal("1")),
    PIECE("قطعة", UnitGroup.COUNT, BigDecimal("1")),
    CARTON("كرتونة", UnitGroup.COUNT, BigDecimal("1")),
    BOX("صندوق", UnitGroup.COUNT, BigDecimal("1")),
    PACKAGE("عبوة", UnitGroup.COUNT, BigDecimal("1")),
    OTHER("وحدة أخرى", UnitGroup.COUNT, BigDecimal("1"));

    companion object {
        fun safeValueOf(raw: String?): MeasurementUnit =
            entries.firstOrNull { it.name == raw } ?: KILOGRAM
    }
}

enum class UnitGroup { WEIGHT, VOLUME, COUNT }

object UnitConverter {
    /**
     * Converts a scaled quantity from [fromUnit] to [toUnit].
     * For compatible metric units (GRAM <-> KILOGRAM <-> TON, MILLILITER <-> LITER), exact metric conversion applies.
     * For discrete packaging units (CARTON/BOX/PACKAGE -> PIECE or same unit), [customPackFactor] (default 1.0) is used.
     */
    fun convertScaled(
        qtyScaled: Long,
        fromUnit: MeasurementUnit,
        toUnit: MeasurementUnit,
        customPackFactor: BigDecimal = BigDecimal.ONE
    ): Long {
        if (fromUnit == toUnit) return qtyScaled
        val qty = MoneyMath.scaledToBigDecimal(qtyScaled)
        val converted = if (fromUnit.group == toUnit.group && fromUnit.group != UnitGroup.COUNT) {
            qty.multiply(fromUnit.factorToGroupBase)
                .divide(toUnit.factorToGroupBase, 6, RoundingMode.HALF_UP)
        } else {
            qty.multiply(customPackFactor)
        }
        return MoneyMath.bigDecimalToScaled(converted)
    }

    fun compatibleUnits(baseUnit: MeasurementUnit): List<MeasurementUnit> = when (baseUnit.group) {
        UnitGroup.WEIGHT -> listOf(MeasurementUnit.GRAM, MeasurementUnit.KILOGRAM, MeasurementUnit.TON)
        UnitGroup.VOLUME -> listOf(MeasurementUnit.MILLILITER, MeasurementUnit.LITER)
        UnitGroup.COUNT -> listOf(baseUnit, MeasurementUnit.PIECE, MeasurementUnit.CARTON, MeasurementUnit.BOX, MeasurementUnit.PACKAGE, MeasurementUnit.OTHER).distinct()
    }
}
