package com.mystore.manager.export

import android.content.Context
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * تصدير أي جدول تقرير إلى ملف CSV متوافق مع Excel و Google Sheets للغة العربية (UTF-8 مع BOM).
 * يحفظ الملفات داخل cache/exports/ المعرّف في file_paths.xml للمشاركة المباشرة.
 */
@Singleton
class CsvExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val exportDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun exportTable(
        filePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val safePrefix = filePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(exportDir, "${safePrefix}_${DateUtils.formatForFileName()}.csv")

            val sb = StringBuilder()
            // UTF-8 BOM حتى يقرأ Excel الأحرف العربية بشكل صحيح
            sb.append('\uFEFF')
            sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
            rows.forEach { row ->
                sb.appendLine(row.joinToString(",") { escapeCsv(it) })
            }

            FileOutputStream(file).use { out ->
                out.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
            }
            AppResult.Success(file)
        } catch (e: Exception) {
            AppResult.Error("فشل تصدير ملف CSV: ${e.localizedMessage}", e)
        }
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
