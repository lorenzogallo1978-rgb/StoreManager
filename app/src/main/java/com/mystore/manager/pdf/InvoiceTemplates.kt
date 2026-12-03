package com.mystore.manager.pdf

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.mystore.manager.data.datastore.AppSettings

/**
 * مقاس قالب الفاتورة أو الإيصال.
 */
enum class PdfPaperFormat(val title: String) {
    A4("فاتورة A4 قياسية"),
    THERMAL_80MM("إيصال حراري 80mm"),
    THERMAL_58MM("إيصال حراري 58mm")
}

/**
 * نموذج موحّد لسطر داخل الفاتورة (للتوليد والطباعة).
 */
data class PrintableInvoiceLine(
    val name: String,
    val quantityDisplay: String,
    val unitPrice: Long,
    val discount: Long,
    val total: Long
)

/**
 * نموذج موحّد لبيانات الفاتورة القابلة للتصدير PDF أو الطباعة الحرارية.
 */
data class PrintableInvoiceData(
    val title: String,                 // "فاتورة مبيعات" أو "فاتورة مشتريات"
    val invoiceNumber: String,
    val dateTimestamp: Long,
    val dueDateTimestamp: Long?,
    val partyLabel: String,            // "العميل" أو "المورد"
    val partyName: String,
    val partyPhone: String,
    val paymentTypeTitle: String,
    val paymentStatusTitle: String,
    val lines: List<PrintableInvoiceLine>,
    val subtotal: Long,
    val discountAmount: Long,
    val taxRate: Double,
    val taxAmount: Long,
    val shippingCost: Long,
    val totalAmount: Long,
    val paidAmount: Long,
    val remainingAmount: Long,
    val notes: String,
    val qrContent: String
)

/**
 * أدوات مساعدة لقوالب الفواتير وتوليد رمز QR.
 */
object InvoiceTemplates {

    /**
     * توليد صورة QR Code باستخدام ZXing.
     */
    fun generateQrBitmap(content: String, sizePx: Int = 180): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    /**
     * بناء نص رمز QR للفاتورة.
     */
    fun buildInvoiceQrContent(
        settings: AppSettings,
        invoiceNumber: String,
        dateFormatted: String,
        totalAmount: Long
    ): String {
        return buildString {
            appendLine(settings.storeName)
            appendLine("رقم: $invoiceNumber")
            appendLine("التاريخ: $dateFormatted")
            append("الإجمالي: $totalAmount ${settings.currencySymbol}")
        }
    }
}
