package com.mystore.manager.ui.theme

import android.content.Context
import android.util.Log
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface

object AppFonts {
    private const val TAG = "AppFonts"
    private const val FONTS_DIR = "fonts"
    private val preferredFiles = listOf(
        "Cairo-Regular.ttf", "Tajawal-Regular.ttf",
        "Cairo-Medium.ttf", "Tajawal-Medium.ttf"
    )
    @Volatile
    private var cachedFamily: FontFamily? = null
    @Volatile
    var loadedFontFile: String? = null
        private set

    fun family(context: Context): FontFamily {
        cachedFamily?.let { return it }
        synchronized(this) {
            cachedFamily?.let { return it }
            val family = loadFromAssets(context.applicationContext) ?: FontFamily.Default
            cachedFamily = family
            return family
        }
    }

    private fun loadFromAssets(context: Context): FontFamily? {
        return try {
            val available = context.assets.list(FONTS_DIR)?.toList().orEmpty()
            if (available.isEmpty()) return null
            val chosen = preferredFiles.firstOrNull { it in available }
                ?: available.firstOrNull {
                    it.endsWith(".ttf", ignoreCase = true) || it.endsWith(".otf", ignoreCase = true)
                }
                ?: return null
            val androidTypeface = android.graphics.Typeface.createFromAsset(context.assets, "$FONTS_DIR/$chosen")
            loadedFontFile = chosen
            FontFamily(Typeface(androidTypeface))
        } catch (e: Exception) {
            Log.w(TAG, "تعذّر تحميل الخط، سيتم استخدام الخط الافتراضي", e)
            null
        }
    }
}

fun appTypography(family: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}
