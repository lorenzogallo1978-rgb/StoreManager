package com.mystore.manager.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mystore.manager.backup.BackupWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * منسّق جدولة المهام الدورية في الخلفية عبر WorkManager.
 */
@Singleton
class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleAll() {
        scheduleAll(context)
    }

    fun runNotificationsNow() {
        val req = OneTimeWorkRequestBuilder<NotificationWorker>().build()
        WorkManager.getInstance(context).enqueue(req)
    }

    fun runBackupNow() {
        val req = OneTimeWorkRequestBuilder<BackupWorker>().build()
        WorkManager.getInstance(context).enqueue(req)
    }

    companion object {
        private const val WORK_NOTIFICATIONS = "daily_store_notifications"
        private const val WORK_AUTO_BACKUP = "daily_auto_backup"

        fun scheduleAll(context: Context) {
            val wm = WorkManager.getInstance(context)

            val notifRequest = PeriodicWorkRequestBuilder<NotificationWorker>(
                24, TimeUnit.HOURS
            )
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NOTIFICATIONS,
                ExistingPeriodicWorkPolicy.KEEP,
                notifRequest
            )

            val backupConstraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()

            val backupRequest = PeriodicWorkRequestBuilder<BackupWorker>(
                24, TimeUnit.HOURS
            )
                .setConstraints(backupConstraints)
                .setInitialDelay(6, TimeUnit.HOURS)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_AUTO_BACKUP,
                ExistingPeriodicWorkPolicy.KEEP,
                backupRequest
            )
        }
    }
}
