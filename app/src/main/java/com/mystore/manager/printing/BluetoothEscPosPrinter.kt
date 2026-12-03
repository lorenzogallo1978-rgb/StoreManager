package com.mystore.manager.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.ContextCompat
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.pdf.InvoiceTemplates
import com.mystore.manager.pdf.PrintableInvoiceData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

/**
 * وحدة مستقلة ومعزولة للطباعة الحرارية عبر البلوتوث (ESC/POS).
 * تدعم طابعات 58mm (384 نقطة) و 80mm (576 نقطة).
 *
 * ملاحظة مهمة للغة العربية:
 * معظم الطابعات الحرارية الرخيصة لا تدعم العربية أو RTL داخلياً، لذلك نرسم الإيصال
 * كصورة عالية التباين (أبيض وأسود) بـ StaticLayout RTL ثم نرسلها بأمر ESC/POS القياسي (GS v 0)،
 * وهو يعمل على الغالبية العظمى من الطابعات الحرارية دون أي رموز غريبة.
 */
@Singleton
class BluetoothEscPosPrinter @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private fun bluetoothAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(BluetoothManager::class.java)
        return manager?.adapter
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): AppResult<List<PairedPrinterDevice>> {
        val adapter = bluetoothAdapter()
            ?: return AppResult.Error("هذا الجهاز لا يدعم البلوتوث")
        if (!adapter.isEnabled) {
            return AppResult.Error("البلوتوث مغلق، شغّل البلوتوث واقترن بالطابعة أولاً")
        }
        if (!hasConnectPermission()) {
            return AppResult.Error("إذن البلوتوث مطلوب للوصول إلى الطابعات المقترنة")
        }

        val devices = adapter.bondedDevices.orEmpty()
            .map { d -> PairedPrinterDevice(name = d.name ?: "طابعة بلوتوث", address = d.address) }
            .sortedBy { it.name }

        return AppResult.Success(devices)
    }

    @SuppressLint("MissingPermission")
    suspend fun printInvoice(
        deviceAddress: String,
        data: PrintableInvoiceData,
        settings: AppSettings
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        val adapter = bluetoothAdapter()
            ?: return@withContext AppResult.Error("الجهاز لا يدعم البلوتوث")
        if (!adapter.isEnabled) {
            return@withContext AppResult.Error("شغّل البلوتوث أولاً")
        }
        if (!hasConnectPermission()) {
            return@withContext AppResult.Error("إذن الاتصال بالبلوتوث غير ممنوح")
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(deviceAddress)
        } catch (e: Exception) {
            return@withContext AppResult.Error("عنوان الطابعة غير صالح", e)
        }

        val widthDots = if (settings.receiptWidthMm <= 60) 384 else 576
        val receiptBitmap = renderReceiptBitmap(data, settings, widthDots)
        val escPosBytes = buildEscPosPayload(receiptBitmap)

        var socket = try {
            device.createRfcommSocketToServiceRecord(sppUuid)
        } catch (e: Exception) {
            return@withContext AppResult.Error("تعذّر تهيئة اتصال البلوتوث: ${e.localizedMessage}", e)
        }

        try {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            socket.connect()
            socket.outputStream.use { out ->
                // إرسال البيانات على دفعات صغيرة لتجنب امتلاء ذاكرة الطابعة
                val chunkSize = 1024
                var offset = 0
                while (offset < escPosBytes.size) {
                    val len = minOf(chunkSize, escPosBytes.size - offset)
                    out.write(escPosBytes, offset, len)
                    out.flush()
                    offset += len
                    Thread.sleep(15)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("فشلت الطباعة (${e.localizedMessage ?: "تأكد من تشغيل الطابعة واقترابها"})", e)
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun renderReceiptBitmap(
        data: PrintableInvoiceData,
        settings: AppSettings,
        widthDots: Int
    ): Bitmap {
        val margin = 8f
        val contentW = (widthDots - margin * 2).toInt()
        val scale = widthDots / 384f
        val cur = settings.currencySymbol
        val typeface = loadTypeface()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textSize = 28f * scale
            color = Color.BLACK
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textSize = 21f * scale
            color = Color.BLACK
        }
        val normalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 20f * scale
            color = Color.BLACK
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 17f * scale
            color = Color.BLACK
        }

        val estimatedH = (560 + data.lines.size * 75 + if (data.qrContent.isNotBlank()) 170 else 0)
        val bitmap = Bitmap.createBitmap(widthDots, estimatedH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val sepPaint = Paint().apply { color = Color.BLACK; strokeWidth = 2f }
        var y = 12f

        y += drawRtl(canvas, settings.storeName, titlePaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        if (settings.storePhone.isNotBlank()) {
            y += drawRtl(canvas, settings.storePhone, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        if (settings.storeAddress.isNotBlank()) {
            y += drawRtl(canvas, settings.storeAddress, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        y += 8f
        canvas.drawLine(margin, y, widthDots - margin, y, sepPaint)
        y += 8f

        y += drawRtl(canvas, "${data.title} #${data.invoiceNumber}", boldPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        y += drawRtl(canvas, DateUtils.formatDateTime(data.dateTimestamp), smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        y += drawRtl(canvas, "${data.partyLabel}: ${data.partyName}", normalPaint, margin, y, contentW)
        y += 8f
        canvas.drawLine(margin, y, widthDots - margin, y, sepPaint)
        y += 8f

        data.lines.forEach { line ->
            y += drawRtl(canvas, line.name, boldPaint, margin, y, contentW)
            val totalW = (contentW * 0.36f).toInt()
            val detailW = contentW - totalW
            val h1 = drawRtl(canvas, "${line.quantityDisplay} × ${MoneyUtils.formatNumberOnly(line.unitPrice)}", smallPaint, margin + totalW, y, detailW)
            val h2 = drawRtl(canvas, MoneyUtils.formatNumberOnly(line.total), boldPaint, margin, y, totalW, Layout.Alignment.ALIGN_OPPOSITE)
            y += maxOf(h1, h2) + 8f
        }

        canvas.drawLine(margin, y, widthDots - margin, y, sepPaint)
        y += 8f

        fun row(label: String, value: String, bold: Boolean = false) {
            val p = if (bold) boldPaint else normalPaint
            val valW = (contentW * 0.48f).toInt()
            val lblW = contentW - valW
            val h1 = drawRtl(canvas, label, p, margin + valW, y, lblW)
            val h2 = drawRtl(canvas, value, p, margin, y, valW, Layout.Alignment.ALIGN_OPPOSITE)
            y += maxOf(h1, h2) + 4f
        }

        if (data.discountAmount > 0L) row("الخصم:", "- ${MoneyUtils.format(data.discountAmount, cur)}")
        if (data.taxAmount > 0L) row("الضريبة:", MoneyUtils.format(data.taxAmount, cur))
        row("الإجمالي:", MoneyUtils.format(data.totalAmount, cur), bold = true)
        row("المدفوع:", MoneyUtils.format(data.paidAmount, cur))
        if (data.remainingAmount > 0L) row("المتبقي:", MoneyUtils.format(data.remainingAmount, cur), bold = true)

        val qrSize = (130 * scale).toInt()
        val qr = InvoiceTemplates.generateQrBitmap(data.qrContent, qrSize)
        if (qr != null) {
            y += 10f
            val left = (widthDots - qrSize) / 2f
            canvas.drawBitmap(qr, left, y, null)
            y += qrSize + 8f
        }

        if (settings.invoiceFooter.isNotBlank()) {
            y += 6f
            y += drawRtl(canvas, settings.invoiceFooter, smallPaint, margin, y, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        y += 24f

        val finalHeight = y.toInt().coerceIn(100, estimatedH)
        return Bitmap.createBitmap(bitmap, 0, 0, widthDots, finalHeight)
    }

    private fun buildEscPosPayload(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        // تهيئة الطابعة ESC @
        out.write(byteArrayOf(0x1B, 0x40))

        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8

        // أمر Raster Bit Image: GS v 0 m xL xH yL yH
        out.write(0x1D)
        out.write(0x76)
        out.write(0x30)
        out.write(0x00) // normal mode
        out.write(widthBytes and 0xFF)
        out.write((widthBytes shr 8) and 0xFF)
        out.write(height and 0xFF)
        out.write((height shr 8) and 0xFF)

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            for (xByte in 0 until widthBytes) {
                var slice = 0
                for (bit in 0 until 8) {
                    val x = xByte * 8 + bit
                    if (x < width) {
                        val c = pixels[y * width + x]
                        val luminance = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                        if (luminance < 160) {
                            slice = slice or (1 shl (7 - bit))
                        }
                    }
                }
                out.write(slice)
            }
        }

        // تغذية 4 أسطر + قص جزئي إن دعمته الطابعة
        out.write(byteArrayOf(0x1B, 0x64, 0x04))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    private fun loadTypeface(): Typeface {
        val candidates = listOf("fonts/Cairo-Regular.ttf", "fonts/Tajawal-Regular.ttf")
        for (path in candidates) {
            runCatching { return Typeface.createFromAsset(context.assets, path) }
        }
        return Typeface.DEFAULT
    }

    private fun drawRtl(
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
