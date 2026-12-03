package com.mystore.manager.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.datastore.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * مساعد مشاركة الملفات (PDF / CSV / نسخ احتياطي) عبر FileProvider،
 * وإرسال الرسائل عبر SMS وتطبيقات النظام، واستبدال متغيرات قوالب الرسائل.
 */
@Singleton
class ShareHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun uriForFile(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun openPdf(file: File): AppResult<Unit> {
        return try {
            val uri = uriForFile(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "فتح ملف PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("لا يوجد تطبيق مثبت لعرض ملفات PDF", e)
        }
    }

    fun shareFile(file: File, mimeType: String, title: String = "مشاركة ملف", text: String? = null): AppResult<Unit> {
        return try {
            val uri = uriForFile(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!text.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("تعذّرت مشاركة الملف: ${e.localizedMessage}", e)
        }
    }

    fun shareText(text: String, title: String = "مشاركة"): AppResult<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("تعذّرت المشاركة: ${e.localizedMessage}", e)
        }
    }

    fun sendSms(phone: String, message: String): AppResult<Unit> {
        return try {
            val cleanPhone = phone.filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$cleanPhone")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("تعذّر فتح تطبيق الرسائل القصيرة SMS", e)
        }
    }

    /**
     * تعبئة قالب رسالة الفاتورة أو تذكير الدين أو كشف الحساب بالقيم الفعلية.
     */
    fun formatTemplate(
        template: String,
        settings: AppSettings,
        partyName: String,
        invoiceNumber: String = "",
        dateTimestamp: Long = DateUtils.now(),
        totalAmount: Long = 0L,
        paidAmount: Long = 0L,
        remainingAmount: Long = 0L,
        balance: Long = 0L
    ): String {
        val cur = settings.currencySymbol
        return template
            .replace("{الاسم}", partyName)
            .replace("{رقم_الفاتورة}", invoiceNumber)
            .replace("{التاريخ}", DateUtils.formatDate(dateTimestamp))
            .replace("{الإجمالي}", MoneyUtils.format(totalAmount, cur))
            .replace("{المدفوع}", MoneyUtils.format(paidAmount, cur))
            .replace("{الباقي}", MoneyUtils.format(remainingAmount, cur))
            .replace("{الرصيد}", MoneyUtils.format(balance, cur))
            .replace("{المحل}", settings.storeName)
            .replace("{الهاتف}", settings.storePhone)
    }
}
