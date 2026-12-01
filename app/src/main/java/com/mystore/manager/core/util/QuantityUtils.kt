package com.mystore.manager.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * معالج الكميات.
 * تُخزَّن الكميات كأعداد صحيحة بدقة 1000 (Milli-Units):
 *   قطعة واحدة = 1000
 *   1.5 كيلو    = 1500
 *   0.25 متر    = 250
 * بهذا ندعم القطع والكسور معاً بدون أخطاء عشرية.
 */
object QuantityUtils {

    const val SCALE = 1000L
    private val numberLocale = Locale.US

    private fun symbols() = DecimalFormatSymbols(numberLocale).apply {
        decimalSeparator = '.'
        groupingSeparator = ','
    }

    /** مثال: 1500 -> "1.5 كيلو" ، 3000 -> "3 قطعة" */
    fun toDisplay(milliQuantity: Long, unit: String = ""): String {
        val number = toDisplayNumberOnly(milliQuantity)
        return if (unit.isBlank()) number else "$number $unit"
    }

    fun toDisplayNumberOnly(milliQuantity: Long): String {
        return if (milliQuantity % SCALE == 0L) {
            DecimalFormat("#,##0", symbols()).format(milliQuantity / SCALE)
        } else {
            DecimalFormat("#,##0.###", symbols()).format(milliQuantity.toDouble() / SCALE.toDouble())
        }
    }

    /** مثال: "1.5" -> 1500 ، "3" -> 3000 */
    fun parseFromInput(input: String): Long {
        if (input.isBlank()) return 0L
        val clean = MoneyUtils.normalizeDigits(input)
            .replace("،", ".")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        val value = clean.toDoubleOrNull() ?: 0.0
        return (value * SCALE).roundToLong()
    }

    fun fromWhole(value: Long): Long = value * SCALE

    /**
     * حساب إجمالي سطر: السعر × الكمية (بالميلي) ÷ 1000 مع تقريب صحيح.
     * مثال: 2500 ليرة × 1500 (1.5 كيلو) = 3750 ليرة
     */
    fun lineTotal(unitPrice: Long, milliQuantity: Long): Long {
        return ((unitPrice.toDouble() * milliQuantity.toDouble()) / SCALE.toDouble()).roundToLong()
    }
}
