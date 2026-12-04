package com.mystore.manager.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.notifications.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * عامل دوري (WorkManager) للنسخ الاحتياطي التلقائي لقاعدة البيانات.
 */
@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val settingsDataStore: SettingsDataStore,
    private val backupManager: BackupManager,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val settings = settingsDataStore.current()
            if (!settings.isAutoBackupEnabled) {
                return Result.success()
            }

            when (val res = backupManager.createBackup(isAutomatic = true)) {
                is AppResult.Success -> {
                    notificationHelper.showNotification(
                        channelId = NotificationHelper.CHANNEL_BACKUP,
                        notificationId = NotificationHelper.NOTIF_ID_BACKUP,
                        title = "نسخ احتياطي تلقائي",
                        message = "تم حفظ نسخة احتياطية بنجاح (${res.data.name})"
                    )
                    Result.success()
                }
                is AppResult.Error -> {
                    notificationHelper.showNotification(
                        channelId = NotificationHelper.CHANNEL_BACKUP,
                        notificationId = NotificationHelper.NOTIF_ID_BACKUP,
                        title = "تعذّر النسخ الاحتياطي التلقائي",
                        message = res.message
                    )
                    Result.retry()
                }
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
