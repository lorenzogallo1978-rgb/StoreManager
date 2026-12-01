package com.mystore.manager.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * معالج المبالغ المالية لعملة الليرة.
 * تُخزَّن المبالغ دائماً كـ Long (أعداد صحيحة) لتفادي أخطاء الفاصلة العشرية.
 */
object MoneyUtils {

    // نستخدم Locale إنجليزية للأرقام حتى تظهر 150,000 وليس ١٥٠٬٠٠٠ (أسهل في القراءة والطباعة)
    private val numberLocale = Locale.US

    private fun formatter(): DecimalFormat {
        val symbols = DecimalFormatSymbols(numberLocale).apply { groupingSeparator = ',' }
        return DecimalFormat("#,##0", symbols)
    }

    /** مثال: 150000 -> "150,000 ل.س" */
    fun format(amount: Long, currencySymbol: String = "ل.س"): String {
        return "${formatter().format(amount)} $currencySymbol"
    }

    /** مثال: 150000 -> "150,000" */
    fun formatNumberOnly(amount: Long): String = formatter().format(amount)

    /** تحويل النص المُدخل من المستخدم إلى Long بأمان (يقبل الأرقام العربية والفواصل). */
    fun parseToLong(input: String): Long {
        if (input.isBlank()) return 0L
        val clean = normalizeDigits(input)
            .replace(",", "")
            .replace("،", "")
            .replace(" ", "")
            .trim()
        // إن أدخل المستخدم كسراً (مثل 1500.75) نقرّبه لأقرب ليرة
        return clean.toLongOrNull() ?: clean.toDoubleOrNull()?.roundToLong() ?: 0L
    }

    /** حساب نسبة مئوية من مبلغ مع تقريب صحيح. مثال: 10% من 150000 = 15000 */
    fun percentageOf(amount: Long, percentage: Double): Long {
        if (amount <= 0L || percentage <= 0.0) return 0L
        return (amount * (percentage / 100.0)).roundToLong()
    }

    /** تحويل الأرقام العربية (٠١٢) إلى لاتينية (012). */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(
                when (ch) {
                    '٠', '۰' -> '0'
                    '١', '۱' -> '1'
                    '٢', '۲' -> '2'
                    '٣', '۳' -> '3'
                    '٤', '۴' -> '4'
                    '٥', '۵' -> '5'
                    '٦', '۶' -> '6'
                    '٧', '۷' -> '7'
                    '٨', '۸' -> '8'
                    '٩', '۹' -> '9'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }
}
