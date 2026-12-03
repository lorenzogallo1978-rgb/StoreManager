package com.mystore.manager.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.domain.model.PartyStatement
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * مولّد ملفات PDF الأصلي من أندرويد (PdfDocument + StaticLayout لدعم العربية RTL بالكامل).
 * القوالب المدعومة:
 *  - A4 (595 × 842 نقطة) للفواتير وكشوف الحساب الاحترافية.
 *  - إيصال حراري 80mm (226 نقطة عرض).
 *  - إيصال حراري 58mm (164 نقطة عرض).
 */
@Singleton
class PdfGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val pdfDir: File
        get() = File(context.cacheDir, "pdf").apply { mkdirs() }

    private fun loadTypeface(): Typeface {
        val candidates = listOf("fonts/Cairo-Regular.ttf", "fonts/Tajawal-Regular.ttf")
        for (path in candidates) {
            runCatching { return Typeface.createFromAsset(context.assets, path) }
        }
        return Typeface.DEFAULT
    }

    private fun loadLogoBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val f = File(path)
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
    }

    suspend fun generateInvoicePdf(
        data: PrintableInvoiceData,
        settings: AppSettings,
        format: PdfPaperFormat
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val file = when (format) {
                PdfPaperFormat.A4 -> buildA4Invoice(data, settings)
                PdfPaperFormat.THERMAL_80MM -> buildThermalInvoice(data, settings, widthPt = 226)
                PdfPaperFormat.THERMAL_58MM -> buildThermalInvoice(data, settings, widthPt = 164)
            }
            AppResult.Success(file)
        } catch (e: Exception) {
            AppResult.Error("تعذّر إنشاء ملف PDF: ${e.localizedMessage}", e)
        }
    }

    suspend fun generateStatementPdf(
        statement: PartyStatement,
        partyType: PartyType,
        settings: AppSettings
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val file = buildA4Statement(statement, partyType, settings)
            AppResult.Success(file)
        } catch (e: Exception) {
            AppResult.Error("تعذّر إنشاء كشف الحساب PDF: ${e.localizedMessage}", e)
        }
    }

    // ==================== 1) فاتورة A4 ====================

    private fun buildA4Invoice(data: PrintableInvoiceData, settings: AppSettings): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = (pageWidth - margin * 2).toInt()
        val cur = settings.currencySymbol
        val baseTypeface = loadTypeface()

        val document = PdfDocument()
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            document.finishPage(page)
            pageNum++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        val titlePaint = makeTextPaint(baseTypeface, 16f, Color.parseColor("#00695C"), bold = true)
        val headerBold = makeTextPaint(baseTypeface, 11f, Color.BLACK, bold = true)
        val normalPaint = makeTextPaint(baseTypeface, 10f, Color.DKGRAY, bold = false)
        val smallPaint = makeTextPaint(baseTypeface, 9f, Color.GRAY, bold = false)
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }
        val boxBgPaint = Paint().apply {
            color = Color.parseColor("#E0F2F1")
            style = Paint.Style.FILL
        }

        // الترويسة: شعار + بيانات المحل
        val logo = loadLogoBitmap(settings.storeLogoPath)
        val qr = InvoiceTemplates.generateQrBitmap(data.qrContent, 110)

        if (logo != null) {
            val dest = android.graphics.RectF(pageWidth - margin - 52f, y, pageWidth - margin, y + 52f)
            canvas.drawBitmap(logo, null, dest, null)
        }
        if (qr != null) {
            val destQr = android.graphics.RectF(margin, y, margin + 56f, y + 56f)
            canvas.drawBitmap(qr, null, destQr, null)
        }

        val headerTextWidth = (contentWidth - (if (logo != null) 62 else 0) - (if (qr != null) 64 else 0)).coerceAtLeast(150)
        val headerX = if (qr != null) margin + 62f else margin
        var hy = y
        hy += drawRtlText(canvas, settings.storeName, titlePaint, headerX, hy, headerTextWidth, Layout.Alignment.ALIGN_CENTER)
        if (settings.storePhone.isNotBlank()) {
            hy += drawRtlText(canvas, "هاتف: ${settings.storePhone}", normalPaint, headerX, hy, headerTextWidth, Layout.Alignment.ALIGN_CENTER)
        }
        if (settings.storeAddress.isNotBlank()) {
            hy += drawRtlText(canvas, settings.storeAddress, smallPaint, headerX, hy, headerTextWidth, Layout.Alignment.ALIGN_CENTER)
        }

        y = maxOf(hy, y + 60f) + 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 10f

        // شريط عنوان الفاتورة
        canvas.drawRect(margin, y, pageWidth - margin, y + 28f, boxBgPaint)
        drawRtlText(canvas, "${data.title} — ${data.invoiceNumber}", titlePaint, margin, y + 4f, contentWidth, Layout.Alignment.ALIGN_CENTER)
        y += 36f

        // معلومات العميل والتاريخ
        val halfW = (contentWidth / 2) - 8
        val yLeft = drawRtlText(
            canvas,
            "${data.partyLabel}: ${data.partyName}${if (data.partyPhone.isNotBlank()) "\nالهاتف: ${data.partyPhone}" else ""}",
            normalPaint,
            pageWidth - margin - halfW,
            y,
            halfW
        )
        val dateText = buildString {
            append("التاريخ: ${DateUtils.formatDateTime(data.dateTimestamp)}")
            append("\nالدفع: ${data.paymentTypeTitle} (${data.paymentStatusTitle})")
            data.dueDateTimestamp?.let { append("\nالاستحقاق: ${DateUtils.formatDate(it)}") }
        }
        val yRight = drawRtlText(canvas, dateText, normalPaint, margin, y, halfW)
        y += maxOf(yLeft, yRight) + 12f

        // ترويسة جدول الأصناف (من اليمين لليسار)
        val colNameW = (contentWidth * 0.40f).toInt()
        val colQtyW = (contentWidth * 0.18f).toInt()
        val colPriceW = (contentWidth * 0.20f).toInt()
        val colTotalW = contentWidth - colNameW - colQtyW - colPriceW

        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 24f, boxBgPaint)
            var rx = pageWidth - margin
            rx -= colNameW
            drawRtlText(canvas, "الصنف", headerBold, rx, y + 4f, colNameW)
            rx -= colQtyW
            drawRtlText(canvas, "الكمية", headerBold, rx, y + 4f, colQtyW, Layout.Alignment.ALIGN_CENTER)
            rx -= colPriceW
            drawRtlText(canvas, "السعر", headerBold, rx, y + 4f, colPriceW, Layout.Alignment.ALIGN_CENTER)
            rx -= colTotalW
            drawRtlText(canvas, "الإجمالي", headerBold, rx, y + 4f, colTotalW, Layout.Alignment.ALIGN_OPPOSITE)
            y += 28f
        }

        drawTableHeader()

        data.lines.forEachIndexed { idx, line ->
            if (y > pageHeight - 170f) {
                newPage()
                drawTableHeader()
            }
            var rx = pageWidth - margin
            rx -= colNameW
            val h1 = drawRtlText(canvas, "${idx + 1}. ${line.name}", normalPaint, rx, y, colNameW - 4)
            rx -= colQtyW
            val h2 = drawRtlText(canvas, line.quantityDisplay, normalPaint, rx, y, colQtyW, Layout.Alignment.ALIGN_CENTER)
            rx -= colPriceW
            val h3 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.unitPrice), normalPaint, rx, y, colPriceW, Layout.Alignment.ALIGN_CENTER)
            rx -= colTotalW
            val h4 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.total), normalPaint, rx, y, colTotalW, Layout.Alignment.ALIGN_OPPOSITE)

            y += maxOf(h1, h2, h3, h4) + 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 6f
        }

        if (y > pageHeight - 160f) newPage()
        y += 8f

        // ملخص المبالغ
        val summaryW = 240
        val summaryX = margin
        fun drawSummaryRow(label: String, amountStr: String, bold: Boolean = false) {
            val p = if (bold) headerBold else normalPaint
            val hA = drawRtlText(canvas, label, p, summaryX + 110f, y, summaryW - 110)
            val hB = drawRtlText(canvas, amountStr, p, summaryX, y, 105, Layout.Alignment.ALIGN_OPPOSITE)
            y += maxOf(hA, hB) + 4f
        }

        drawSummaryRow("المجموع الفرعي:", MoneyUtils.format(data.subtotal, cur))
        if (data.discountAmount > 0L) drawSummaryRow("الخصم:", "- ${MoneyUtils.format(data.discountAmount, cur)}")
        if (data.taxAmount > 0L) drawSummaryRow("الضريبة (${data.taxRate}%):", MoneyUtils.format(data.taxAmount, cur))
        if (data.shippingCost > 0L) drawSummaryRow("مصاريف النقل:", MoneyUtils.format(data.shippingCost, cur))
        canvas.drawLine(summaryX, y, summaryX + summaryW, y, linePaint)
        y += 4f
        drawSummaryRow("الإجمالي النهائي:", MoneyUtils.format(data.totalAmount, cur), bold = true)
        drawSummaryRow("المدفوع:", MoneyUtils.format(data.paidAmount, cur))
        drawSummaryRow("المتبقي:", MoneyUtils.format(data.remainingAmount, cur), bold = true)

        if (data.notes.isNotBlank()) {
            y += 8f
            y += drawRtlText(canvas, "ملاحظات: ${data.notes}", smallPaint, margin, y, contentWidth)
        }

        if (settings.invoiceFooter.isNotBlank()) {
            y += 14f
            drawRtlText(canvas, settings.invoiceFooter, smallPaint, margin, y, contentWidth, Layout.Alignment.ALIGN_CENTER)
        }

        document.finishPage(page)

        val safeNum = data.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(pdfDir, "invoice_${safeNum}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        outFile
    }

    // ==================== 2) إيصال حراري 58mm / 80mm ====================

    private fun buildThermalInvoice(data: PrintableInvoiceData, settings: AppSettings, widthPt: Int): File {
        val margin = 8f
        val contentW = (widthPt - margin * 2).toInt()
        val cur = settings.currencySymbol
        val baseTypeface = loadTypeface()
        val scale = if (widthPt < 200) 0.86f else 1f

        val titlePaint = makeTextPaint(baseTypeface, 11f * scale, Color.BLACK, bold = true)
        val boldPaint = makeTextPaint(baseTypeface, 8.5f * scale, Color.BLACK, bold = true)
        val normalPaint = makeTextPaint(baseTypeface, 8f * scale, Color.BLACK, bold = false)
        val smallPaint = makeTextPaint(baseTypeface, 7f * scale, Color.DKGRAY, bold = false)
        val dashPaint = Paint().apply { color = Color.BLACK; strokeWidth = 0.8f }

        // حساب الارتفاع المطلوب مسبقاً عبر رسم تجريبي أو تقدير دقيق
        val estimatedHeight = (240 + data.lines.size * 34 + if (data.qrContent.isNotBlank()) 90 else 0).coerceAtLeast(320)
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(widthPt, estimatedHeight, 1).create())
        val canvas = page.canvas
        var y = 10f

        y += drawRtlText(canvas, settings.storeName, titlePaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        if (settings.storePhone.isNotBlank()) {
            y += drawRtlText(canvas, settings.storePhone, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        if (settings.storeAddress.isNotBlank()) {
            y += drawRtlText(canvas, settings.storeAddress, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }

        y += 4f
        canvas.drawLine(margin, y, widthPt - margin, y, dashPaint)
        y += 5f

        y += drawRtlText(canvas, "${data.title} #${data.invoiceNumber}", boldPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        y += drawRtlText(canvas, DateUtils.formatDateTime(data.dateTimestamp), smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        y += drawRtlText(canvas, "${data.partyLabel}: ${data.partyName}", normalPaint, margin, y, contentW)

        y += 4f
        canvas.drawLine(margin, y, widthPt - margin, y, dashPaint)
        y += 5f

        data.lines.forEach { line ->
            y += drawRtlText(canvas, line.name, boldPaint, margin, y, contentW)
            val detail = "${line.quantityDisplay} × ${MoneyUtils.formatNumberOnly(line.unitPrice)}"
            val h1 = drawRtlText(canvas, detail, smallPaint, margin + 62f, y, (contentW - 62).coerceAtLeast(40))
            val h2 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.total), normalPaint, margin, y, 60, Layout.Alignment.ALIGN_OPPOSITE)
            y += maxOf(h1, h2) + 3f
        }

        canvas.drawLine(margin, y, widthPt - margin, y, dashPaint)
        y += 5f

        fun thermalRow(label: String, valStr: String, bold: Boolean = false) {
            val p = if (bold) boldPaint else normalPaint
            val h1 = drawRtlText(canvas, label, p, margin + 70f, y, (contentW - 70).coerceAtLeast(40))
            val h2 = drawRtlText(canvas, valStr, p, margin, y, 68, Layout.Alignment.ALIGN_OPPOSITE)
            y += maxOf(h1, h2) + 2f
        }

        if (data.discountAmount > 0L) thermalRow("الخصم:", "- ${MoneyUtils.formatNumberOnly(data.discountAmount)}")
        if (data.taxAmount > 0L) thermalRow("الضريبة:", MoneyUtils.formatNumberOnly(data.taxAmount))
        thermalRow("الإجمالي:", MoneyUtils.format(data.totalAmount, cur), bold = true)
        thermalRow("المدفوع:", MoneyUtils.format(data.paidAmount, cur))
        if (data.remainingAmount > 0L) thermalRow("المتبقي:", MoneyUtils.format(data.remainingAmount, cur), bold = true)

        val qr = InvoiceTemplates.generateQrBitmap(data.qrContent, 80)
        if (qr != null) {
            y += 6f
            val qrSize = 56f
            val left = (widthPt - qrSize) / 2f
            canvas.drawBitmap(qr, null, android.graphics.RectF(left, y, left + qrSize, y + qrSize), null)
            y += qrSize + 4f
        }

        if (settings.invoiceFooter.isNotBlank()) {
            y += 4f
            drawRtlText(canvas, settings.invoiceFooter, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }

        document.finishPage(page)

        val safeNum = data.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(pdfDir, "receipt_${safeNum}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        outFile
    }

    // ==================== 3) كشف حساب A4 ====================

    private fun buildA4Statement(
        statement: PartyStatement,
        partyType: PartyType,
        settings: AppSettings
    ): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = (pageWidth - margin * 2).toInt()
        val cur = settings.currencySymbol
        val baseTypeface = loadTypeface()

        val document = PdfDocument()
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            document.finishPage(page)
            pageNum++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        val titlePaint = makeTextPaint(baseTypeface, 15f, Color.parseColor("#00695C"), bold = true)
        val headerBold = makeTextPaint(baseTypeface, 10.5f, Color.BLACK, bold = true)
        val normalPaint = makeTextPaint(baseTypeface, 9.5f, Color.DKGRAY, bold = false)
        val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
        val bgPaint = Paint().apply { color = Color.parseColor("#E0F2F1"); style = Paint.Style.FILL }

        y += drawRtlText(canvas, settings.storeName, titlePaint, margin, y, contentWidth, Layout.Alignment.ALIGN_CENTER)
        y += drawRtlText(
            canvas,
            "كشف حساب ${partyType.title}: ${statement.partyName}",
            headerBold,
            margin,
            y,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        y += drawRtlText(
            canvas,
            "تاريخ الطباعة: ${DateUtils.formatDateTime(DateUtils.now())} | الرصيد الحالي: ${MoneyUtils.format(statement.currentBalance, cur)}",
            normalPaint,
            margin,
            y,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 10f

        val colDateW = 78
        val colDescW = contentWidth - colDateW - 85 - 85 - 95
        val colDebitW = 85
        val colCreditW = 85
        val colBalW = 95

        fun drawHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 24f, bgPaint)
            var rx = pageWidth - margin
            rx -= colDateW; drawRtlText(canvas, "التاريخ", headerBold, rx, y + 4f, colDateW)
            rx -= colDescW; drawRtlText(canvas, "البيان", headerBold, rx, y + 4f, colDescW)
            rx -= colDebitW; drawRtlText(canvas, "عليه", headerBold, rx, y + 4f, colDebitW, Layout.Alignment.ALIGN_CENTER)
            rx -= colCreditW; drawRtlText(canvas, "له", headerBold, rx, y + 4f, colCreditW, Layout.Alignment.ALIGN_CENTER)
            rx -= colBalW; drawRtlText(canvas, "الرصيد", headerBold, rx, y + 4f, colBalW, Layout.Alignment.ALIGN_OPPOSITE)
            y += 28f
        }

        drawHeader()

        statement.lines.forEach { line ->
            if (y > pageHeight - 90f) {
                newPage()
                drawHeader()
            }
            var rx = pageWidth - margin
            rx -= colDateW; val h1 = drawRtlText(canvas, DateUtils.formatDate(line.date), normalPaint, rx, y, colDateW)
            rx -= colDescW; val h2 = drawRtlText(canvas, "${line.type.title} (${line.referenceNumber})", normalPaint, rx, y, colDescW - 4)
            rx -= colDebitW; val h3 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.debit), normalPaint, rx, y, colDebitW, Layout.Alignment.ALIGN_CENTER)
            rx -= colCreditW; val h4 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.credit), normalPaint, rx, y, colCreditW, Layout.Alignment.ALIGN_CENTER)
            rx -= colBalW; val h5 = drawRtlText(canvas, MoneyUtils.formatNumberOnly(line.runningBalance), headerBold, rx, y, colBalW, Layout.Alignment.ALIGN_OPPOSITE)

            y += maxOf(h1, h2, h3, h4, h5) + 5f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 5f
        }

        document.finishPage(page)
        val outFile = File(pdfDir, "statement_${statement.partyId}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        outFile
    }

    // ==================== أدوات الرسم RTL ====================

    private fun makeTextPaint(typeface: Typeface, sizePt: Float, color: Int, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
            textSize = sizePt
            this.color = color
        }
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (width <= 0) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
