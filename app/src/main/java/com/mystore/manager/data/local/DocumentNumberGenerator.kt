package com.mystore.manager.data.local

import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.entity.SettingEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * مولّد أرقام المستندات المتسلسلة (فواتير بيع، شراء، دفعات، مرتجعات).
 * يُستدعى داخل db.withTransaction لضمان عدم تكرار الأرقام أبداً.
 */
@Singleton
class DocumentNumberGenerator @Inject constructor(
    private val db: AppDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val settingDao = db.settingDao()

    suspend fun nextSaleNumber(): String {
        val settings = settingsDataStore.current()
        return nextFormatted(KEY_SALE, settings.salePrefix, settings.numberWidth)
    }

    suspend fun nextPurchaseNumber(): String {
        val settings = settingsDataStore.current()
        return nextFormatted(KEY_PURCHASE, settings.purchasePrefix, settings.numberWidth)
    }

    suspend fun nextPaymentNumber(): String {
        val settings = settingsDataStore.current()
        return nextFormatted(KEY_PAYMENT, settings.paymentPrefix, settings.numberWidth)
    }

    suspend fun nextReturnNumber(): String {
        val settings = settingsDataStore.current()
        return nextFormatted(KEY_RETURN, settings.returnPrefix, settings.numberWidth)
    }

    private suspend fun nextFormatted(key: String, prefix: String, width: Int): String {
        val current = settingDao.getValue(key)?.toLongOrNull() ?: 0L
        val next = current + 1L
        settingDao.setValue(SettingEntity(key = key, value = next.toString()))
        val padded = next.toString().padStart(width.coerceIn(1, 8), '0')
        return "$prefix$padded"
    }

    companion object {
        const val KEY_SALE = "counter_sale"
        const val KEY_PURCHASE = "counter_purchase"
        const val KEY_PAYMENT = "counter_payment"
        const val KEY_RETURN = "counter_return"
    }
}
