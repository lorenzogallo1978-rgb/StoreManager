package com.mystore.manager.share

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.PhoneUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

enum class WhatsAppApp(val packageName: String, val title: String) {
    REGULAR("com.whatsapp", "واتساب"),
    BUSINESS("com.whatsapp.w4b", "واتساب بزنس")
}

/**
 * إرسال الرسائل وملفات PDF عبر واتساب أو واتساب بزنس.
 *
 * القيد التقني في أندرويد:
 * لا يسمح نظام أندرويد وواتساب بالإرسال الصامت التلقائي دون ضغط المستخدم على زر "إرسال"
 * داخل تطبيق واتساب. للإرسال الآلي الكامل من الخادم يلزم مستقبلاً ربط WhatsApp Business Cloud API.
 */
@Singleton
class WhatsAppSender @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shareHelper: ShareHelper
) {

    fun isPackageInstalled(pkg: String): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun installedApps(): List<WhatsAppApp> =
        WhatsAppApp.entries.filter { isPackageInstalled(it.packageName) }

    fun firstAvailablePackage(): String? =
        installedApps().firstOrNull()?.packageName

    /**
     * فتح محادثة العميل برقمه عبر رابط wa.me مع نص جاهز،
     * أو استخدام تطبيق واتساب محدد إن توفرت النسختان.
     */
    fun openChatWithMessage(
        phone: String,
        message: String,
        countryCode: String = PhoneUtils.DEFAULT_COUNTRY_CODE,
        preferredApp: WhatsAppApp? = null
    ): AppResult<Unit> {
        val intlPhone = PhoneUtils.formatForWhatsApp(phone, countryCode)
        if (intlPhone.length < 7) {
            return AppResult.Error("رقم الهاتف غير صالح أو غير مسجّل لإرساله عبر واتساب")
        }

        val installed = installedApps()
        if (installed.isEmpty()) {
            return AppResult.Error("تطبيق واتساب أو واتساب بزنس غير مثبّت على هذا الهاتف")
        }

        return try {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://wa.me/$intlPhone?text=$encoded")
            val targetPkg = preferredApp?.takeIf { it in installed }?.packageName
                ?: installed.first().packageName

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            // محاولة ثانية عبر المتصفح إن تعذّر التوجيه المباشر للحزمة
            try {
                val encoded = URLEncoder.encode(message, "UTF-8")
                val fallback = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/$intlPhone?text=$encoded")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                AppResult.Success(Unit)
            } catch (ex: Exception) {
                AppResult.Error("تعذّر فتح محادثة واتساب: ${ex.localizedMessage}", ex)
            }
        }
    }

    /**
     * مشاركة ملف PDF عبر FileProvider إلى واتساب أو واتساب بزنس مباشرة.
     * إن لم يكن أي منهما مثبتاً يعيد رسالة واضحة، ويمكن للمستخدم اختيار مشاركة عامة.
     */
    fun sendPdfToWhatsApp(
        pdfFile: File,
        captionText: String? = null,
        phoneForJidHint: String? = null,
        countryCode: String = PhoneUtils.DEFAULT_COUNTRY_CODE,
        preferredApp: WhatsAppApp? = null
    ): AppResult<Unit> {
        if (!pdfFile.exists()) {
            return AppResult.Error("ملف الفاتورة PDF غير موجود")
        }
        val installed = installedApps()
        if (installed.isEmpty()) {
            return AppResult.Error("تطبيق واتساب غير مثبّت على الجهاز")
        }

        return try {
            val uri = shareHelper.uriForFile(pdfFile)
            val targetPkg = preferredApp?.takeIf { it in installed }?.packageName
                ?: installed.first().packageName

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(targetPkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!captionText.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, captionText)
                }
                if (!phoneForJidHint.isNullOrBlank()) {
                    val intl = PhoneUtils.formatForWhatsApp(phoneForJidHint, countryCode)
                    if (intl.length >= 7) {
                        // تلميح غير رسمي قد تستخدمه بعض إصدارات واتساب لفتح المحادثة مباشرة
                        putExtra("jid", "$intl@s.whatsapp.net")
                    }
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("تعذّرت مشاركة PDF إلى واتساب: ${e.localizedMessage}", e)
        }
    }
}
