package com.mystore.manager.core.util

/**
 * تنسيق أرقام الهواتف للصيغة الدولية المطلوبة في روابط واتساب (wa.me).
 * رمز الدولة الافتراضي 963 (سوريا) ويمكن تغييره من الإعدادات لاحقاً.
 */
object PhoneUtils {

    const val DEFAULT_COUNTRY_CODE = "963"

    /** يُعيد الأرقام فقط بدون + أو مسافات أو رموز. */
    fun digitsOnly(phone: String): String =
        MoneyUtils.normalizeDigits(phone).filter { it.isDigit() }

    /**
     * أمثلة (برمز 963):
     *  "0944 123 456"   -> "963944123456"
     *  "+963944123456"  -> "963944123456"
     *  "00963944123456" -> "963944123456"
     *  "944123456"      -> "963944123456"
     */
    fun formatForWhatsApp(phone: String, countryCode: String = DEFAULT_COUNTRY_CODE): String {
        var clean = digitsOnly(phone)
        if (clean.isEmpty()) return ""

        if (clean.startsWith("00")) clean = clean.substring(2)

        if (clean.startsWith("0")) {
            clean = countryCode + clean.substring(1)
        } else if (!clean.startsWith(countryCode) && clean.length <= 10) {
            clean = countryCode + clean
        }
        return clean
    }

    /** للعرض: "+963 944 123 456" */
    fun formatForDisplay(phone: String, countryCode: String = DEFAULT_COUNTRY_CODE): String {
        val intl = formatForWhatsApp(phone, countryCode)
        if (intl.isEmpty()) return ""
        val local = intl.removePrefix(countryCode)
        val grouped = local.chunked(3).joinToString(" ")
        return "+$countryCode $grouped"
    }

    fun isValidPhone(phone: String): Boolean {
        val d = digitsOnly(phone)
        return d.length in 7..15
    }
}
