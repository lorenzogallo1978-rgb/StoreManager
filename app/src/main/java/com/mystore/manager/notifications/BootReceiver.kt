package com.mystore.manager.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * يستقبل حدث إعادة تشغيل الهاتف أو تحديث التطبيق ويعيد جدولة مهام WorkManager.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Log.i(TAG, "إعادة جدولة مهام الخلفية بعد: ${intent.action}")
                WorkScheduler.scheduleAll(context.applicationContext)
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
