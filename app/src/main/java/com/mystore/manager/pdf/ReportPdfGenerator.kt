package com.mystore.manager.pdf

import android.content.Context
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
import com.mystore.manager.data.datastore.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * مولّد تقارير A4 PDF بالعربية (RTL) مع دعم الصفحات المتعددة تلقائياً.
 */
@Singleton
class ReportPdfGenerator @Inject constructor(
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

    suspend fun generateReportPdf(
        filePrefix: String,
        title: String,
        subtitle: String,
        summaryRows: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>,
        settings: AppSettings
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 30f
            val contentWidth = (pageWidth - margin * 2).toInt()
            val baseTypeface = loadTypeface()

            val titlePaint = makePaint(baseTypeface, 15f, Color.parseColor("#00695C"), bold = true)
            val subPaint = makePaint(baseTypeface, 10f, Color.DKGRAY, bold = false)
            val headerPaint = makePaint(baseTypeface, 10f, Color.BLACK, bold = true)
            val cellPaint = makePaint(baseTypeface, 9.5f, Color.DKGRAY, bold = false)
            val smallPaint = makePaint(baseTypeface, 8.5f, Color.GRAY, bold = false)
            val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
            val bgPaint = Paint().apply { color = Color.parseColor("#E0F2F1"); style = Paint.Style.FILL }

            val document = PdfDocument()
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin

            fun newPage() {
                drawRtlText(canvas, "صفحة $pageNum", smallPaint, margin, pageHeight - 24f, contentWidth, Layout.Alignment.ALIGN_CENTER)
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }

            // الترويسة
            y += drawRtlText(canvas, settings.storeName, titlePaint, margin, y, contentWidth, Layout.Alignment.ALIGN_CENTER)
            y += drawRtlText(canvas, title, headerPaint, margin, y, contentWidth, Layout.Alignment.ALIGN_CENTER)
            if (subtitle.isNotBlank()) {
                y += drawRtlText(canvas, subtitle, subPaint, margin, y, contentWidth, Layout.Alignment.ALIGN_CENTER)
            }
            y += drawRtlText(
                canvas,
                "تاريخ التقرير: ${DateUtils.formatDateTime(DateUtils.now())}",
                smallPaint,
                margin,
                y,
                contentWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 10f

            // بطاقة الملخص (إن وُجدت)
            if (summaryRows.isNotEmpty()) {
                summaryRows.forEach { (label, value) ->
                    if (y > pageHeight - 60f) newPage()
                    val labelW = (contentWidth * 0.55f).toInt()
                    val valW = contentWidth - labelW
                    val h1 = drawRtlText(canvas, label, headerPaint, margin + valW, y, labelW)
                    val h2 = drawRtlText(canvas, value, headerPaint, margin, y, valW, Layout.Alignment.ALIGN_OPPOSITE)
                    y += maxOf(h1, h2) + 5f
                    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                    y += 5f
                }
                y += 10f
            }

            // جدول التفاصيل (إن وُجد)
            if (headers.isNotEmpty()) {
                val colCount = headers.size
                val colWidth = contentWidth / colCount

                fun drawTableHeader() {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 24f, bgPaint)
                    var rx = pageWidth - margin
                    headers.forEachIndexed { idx, h ->
                        rx -= colWidth
                        val align = if (idx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                        drawRtlText(canvas, h, headerPaint, rx, y + 4f, colWidth - 4, align)
                    }
                    y += 28f
                }

                if (y > pageHeight - 90f) newPage()
                drawTableHeader()

                rows.forEach { row ->
                    if (y > pageHeight - 60f) {
                        newPage()
                        drawTableHeader()
                    }
                    var rx = pageWidth - margin
                    var maxH = 14f
                    for (idx in 0 until colCount) {
                        rx -= colWidth
                        val text = row.getOrElse(idx) { "" }
                        val align = if (idx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                        val h = drawRtlText(canvas, text, cellPaint, rx, y, colWidth - 4, align)
                        if (h > maxH) maxH = h
                    }
                    y += maxH + 5f
                    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                    y += 5f
                }
            }

            drawRtlText(canvas, "صفحة $pageNum", smallPaint, margin, pageHeight - 24f, contentWidth, Layout.Alignment.ALIGN_CENTER)
            document.finishPage(page)

            val safePrefix = filePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(pdfDir, "${safePrefix}_${DateUtils.formatForFileName()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
            AppResult.Success(file)
        } catch (e: Exception) {
            AppResult.Error("تعذّر إنشاء التقرير PDF: ${e.localizedMessage}", e)
        }
    }

    private fun makePaint(typeface: Typeface, sizePt: Float, color: Int, bold: Boolean): TextPaint {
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
