package com.mystore.manager.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.exitProcess

data class BackupFileInfo(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val isAutomatic: Boolean
)

/**
 * مدير النسخ الاحتياطي والاستعادة وتصدير جميع البيانات:
 * - إنشاء نسخة كاملة من قاعدة البيانات بعد دمج سجل WAL بأمان.
 * - استعادة نسخة من ملف داخلي أو من أي ملف يختاره المستخدم عبر منتقي النظام.
 * - التحقق من ترويسة ملف SQLite قبل الاستبدال لمنع تلف البيانات.
 * - تصدير جميع الجداول إلى ملف ZIP يحتوي ملفات CSV.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase
) {

    val backupsDir: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun createBackup(isAutomatic: Boolean = false): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            // دمج أي تغييرات معلّقة في ملف WAL داخل ملف قاعدة البيانات الرئيسي
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                c.moveToFirst()
            }

            val dbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
            if (!dbFile.exists() || dbFile.length() == 0L) {
                return@withContext AppResult.Error("ملف قاعدة البيانات غير موجود")
            }

            val prefix = if (isAutomatic) "auto_backup" else "manual_backup"
            val destFile = File(backupsDir, "${prefix}_${DateUtils.formatForFileName()}.db")

            FileInputStream(dbFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (isAutomatic) {
                pruneOldAutoBackups(keepCount = 7)
            }

            AppResult.Success(destFile)
        } catch (e: Exception) {
            AppResult.Error("فشل إنشاء النسخة الاحتياطية: ${e.localizedMessage}", e)
        }
    }

    fun listBackups(): List<BackupFileInfo> {
        return backupsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".db", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                BackupFileInfo(
                    file = f,
                    name = f.name,
                    sizeBytes = f.length(),
                    modifiedAt = f.lastModified(),
                    isAutomatic = f.name.startsWith("auto_")
                )
            }
            .orEmpty()
    }

    fun deleteBackup(file: File): AppResult<Unit> {
        return if (file.exists() && file.delete()) {
            AppResult.Success(Unit)
        } else {
            AppResult.Error("تعذّر حذف ملف النسخة الاحتياطية")
        }
    }

    suspend fun restoreFromFile(sourceFile: File): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() < 100L) {
            return@withContext AppResult.Error("ملف النسخة الاحتياطية غير صالح")
        }
        try {
            val bytes = sourceFile.inputStream().use { it.readNBytes(16) }
            if (!isValidSqliteHeader(bytes)) {
                return@withContext AppResult.Error("الملف المختار ليس قاعدة بيانات صالحة للتطبيق")
            }

            // إنشاء نسخة أمان سريعة قبل الاستبدال
            runCatching { createBackup(isAutomatic = false) }

            val targetDb = context.getDatabasePath(AppDatabase.DATABASE_NAME)
            val walFile = File("${targetDb.absolutePath}-wal")
            val shmFile = File("${targetDb.absolutePath}-shm")

            db.close()
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()

            FileInputStream(sourceFile).use { input ->
                FileOutputStream(targetDb).use { output ->
                    input.copyTo(output)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error("فشلت استعادة النسخة الاحتياطية: ${e.localizedMessage}", e)
        }
    }

    suspend fun restoreFromUri(uri: Uri): AppResult<Unit> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "restore_temp_${System.currentTimeMillis()}.db")
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext AppResult.Error("تعذّر قراءة الملف المحدد")
            stream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            return@withContext restoreFromFile(tempFile)
        } catch (e: Exception) {
            AppResult.Error("تعذّر استيراد النسخة: ${e.localizedMessage}", e)
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /**
     * تصدير جميع جداول قاعدة البيانات كملفات CSV مضغوطة داخل ملف ZIP واحد.
     */
    suspend fun exportAllDataAsZip(): AppResult<File> = withContext(Dispatchers.IO) {
        val tables = listOf(
            "categories", "products", "customers", "suppliers",
            "cash_accounts", "sale_invoices", "sale_items",
            "purchase_invoices", "purchase_items", "payments",
            "expense_categories", "expenses", "incomes",
            "cash_transactions", "stock_movements",
            "return_invoices", "return_items", "audit_logs"
        )
        try {
            val zipFile = File(exportsDir, "store_all_data_${DateUtils.formatForFileName()}.zip")
            val readableDb = db.openHelper.readableDatabase

            ZipOutputStream(FileOutputStream(zipFile)).use { zipOut ->
                for (table in tables) {
                    val csvContent = dumpTableToCsv(readableDb, table)
                    zipOut.putNextEntry(ZipEntry("$table.csv"))
                    zipOut.write(csvContent.toByteArray(StandardCharsets.UTF_8))
                    zipOut.closeEntry()
                }
            }
            AppResult.Success(zipFile)
        } catch (e: Exception) {
            AppResult.Error("فشل تصدير جميع البيانات: ${e.localizedMessage}", e)
        }
    }

    /**
     * إعادة تشغيل التطبيق بعد استعادة قاعدة البيانات لتحديث الاتصال بـ SQLite.
     */
    fun restartApp() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(launchIntent)
        }
        exitProcess(0)
    }

    private fun pruneOldAutoBackups(keepCount: Int) {
        val autos = backupsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("auto_") && it.name.endsWith(".db") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        if (autos.size > keepCount) {
            autos.drop(keepCount).forEach { it.delete() }
        }
    }

    private fun isValidSqliteHeader(header: ByteArray): Boolean {
        if (header.size < 16) return false
        val magic = "SQLite format 3\u0000".toByteArray(StandardCharsets.US_ASCII)
        return header.copyOfRange(0, 16).contentEquals(magic)
    }

    private fun dumpTableToCsv(
        sqliteDb: androidx.sqlite.db.SupportSQLiteDatabase,
        tableName: String
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sqliteDb.query("SELECT * FROM $tableName").use { cursor ->
            val colCount = cursor.columnCount
            val headers = (0 until colCount).map { cursor.getColumnName(it) }
            sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
            while (cursor.moveToNext()) {
                val row = (0 until colCount).map { idx ->
                    when (cursor.getType(idx)) {
                        android.database.Cursor.FIELD_TYPE_NULL -> ""
                        android.database.Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(idx).toString()
                        android.database.Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(idx).toString()
                        android.database.Cursor.FIELD_TYPE_STRING -> cursor.getString(idx) ?: ""
                        android.database.Cursor.FIELD_TYPE_BLOB -> "[BINARY]"
                        else -> ""
                    }
                }
                sb.appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
