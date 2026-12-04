package com.mystore.manager.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mystore.manager.MainActivity
import com.mystore.manager.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * مساعد إنشاء قنوات الإشعارات وعرض التنبيهات للديون والنواقص والنسخ الاحتياطي.
 */
@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun ensureChannelsCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val debtsChannel = NotificationChannel(
            CHANNEL_DEBTS,
            context.getString(R.string.channel_debts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_debts_desc)
        }

        val stockChannel = NotificationChannel(
            CHANNEL_STOCK,
            context.getString(R.string.channel_stock_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_stock_desc)
        }

        val backupChannel = NotificationChannel(
            CHANNEL_BACKUP,
            context.getString(R.string.channel_backup_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_backup_desc)
        }

        manager.createNotificationChannels(listOf(debtsChannel, stockChannel, backupChannel))
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        message: String,
        bigText: String? = null
    ) {
        ensureChannelsCreated()
        if (!hasNotificationPermission()) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        if (!bigText.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    companion object {
        const val CHANNEL_DEBTS = "debts_channel"
        const val CHANNEL_STOCK = "stock_channel"
        const val CHANNEL_BACKUP = "backup_channel"

        const val NOTIF_ID_DEBTS = 1001
        const val NOTIF_ID_STOCK = 1002
        const val NOTIF_ID_BACKUP = 1003
    }
}
