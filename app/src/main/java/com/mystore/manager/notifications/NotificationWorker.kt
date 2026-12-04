package com.mystore.manager.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.dao.ProductDao
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.SaleDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * عامل دوري (WorkManager) يفحص يومياً:
 * 1) فواتير البيع والشراء المتأخرة أو التي اقترب موعد استحقاقها.
 * 2) المنتجات الناقصة أو القريبة من النفاد.
 */
@HiltWorker
class NotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val settingsDataStore: SettingsDataStore,
    private val saleDao: SaleDao,
    private val purchaseDao: PurchaseDao,
    private val productDao: ProductDao,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val settings = settingsDataStore.current()
            val cur = settings.currencySymbol
            val now = DateUtils.now()

            if (settings.isDebtRemindersEnabled) {
                val overdueSales = saleDao.getOverdueInvoicesSync(now)
                val overduePurchases = purchaseDao.getOverdueInvoicesSync(now)

                val soonEnd = DateUtils.plusDays(now, settings.debtReminderDaysBefore.toLong())
                val dueSoonSales = if (settings.debtReminderDaysBefore > 0) {
                    saleDao.getDueSoonInvoicesSync(now, soonEnd)
                } else {
                    emptyList()
                }
                val dueSoonPurchases = if (settings.debtReminderDaysBefore > 0) {
                    purchaseDao.getDueSoonInvoicesSync(now, soonEnd)
                } else {
                    emptyList()
                }

                val overdueCount = overdueSales.size + overduePurchases.size
                val soonCount = dueSoonSales.size + dueSoonPurchases.size

                if (overdueCount > 0 || soonCount > 0) {
                    val overdueTotal = overdueSales.sumOf { it.remainingAmount } +
                        overduePurchases.sumOf { it.remainingAmount }
                    val summary = buildString {
                        if (overdueCount > 0) {
                            append("متأخرة: $overdueCount فاتورة (${MoneyUtils.format(overdueTotal, cur)})")
                        }
                        if (soonCount > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("قريبة الاستحقاق: $soonCount فاتورة")
                        }
                    }
                    val details = buildString {
                        if (overdueSales.isNotEmpty()) {
                            appendLine("• فواتير بيع متأخرة: ${overdueSales.joinToString("، ") { it.invoiceNumber }}")
                        }
                        if (overduePurchases.isNotEmpty()) {
                            appendLine("• فواتير شراء متأخرة: ${overduePurchases.joinToString("، ") { it.invoiceNumber }}")
                        }
                        if (dueSoonSales.isNotEmpty()) {
                            appendLine("• مستحقة قريباً (بيع): ${dueSoonSales.joinToString("، ") { it.invoiceNumber }}")
                        }
                        if (dueSoonPurchases.isNotEmpty()) {
                            append("• مستحقة قريباً (شراء): ${dueSoonPurchases.joinToString("، ") { it.invoiceNumber }}")
                        }
                    }

                    notificationHelper.showNotification(
                        channelId = NotificationHelper.CHANNEL_DEBTS,
                        notificationId = NotificationHelper.NOTIF_ID_DEBTS,
                        title = "تذكير الديون والاستحقاقات",
                        message = summary,
                        bigText = details.trim()
                    )
                }
            }

            if (settings.isLowStockAlertsEnabled) {
                val lowProducts = productDao.getLowStockProductsSync()
                if (lowProducts.isNotEmpty()) {
                    val names = lowProducts.take(5).joinToString("، ") { it.name }
                    val extra = if (lowProducts.size > 5) " و(${lowProducts.size - 5}) أخرى" else ""
                    notificationHelper.showNotification(
                        channelId = NotificationHelper.CHANNEL_STOCK,
                        notificationId = NotificationHelper.NOTIF_ID_STOCK,
                        title = "تنبيه نواقص المخزون (${lowProducts.size})",
                        message = "$names$extra",
                        bigText = "المنتجات تحت حد التنبيه:\n$names$extra"
                    )
                }
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
