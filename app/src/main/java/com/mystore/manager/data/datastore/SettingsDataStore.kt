package com.mystore.manager.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "store_settings")

object ThemeMode {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
}

data class AppSettings(
    val isFirstRun: Boolean = true,
    val storeName: String = "محلي التجاري",
    val storePhone: String = "",
    val storeAddress: String = "",
    val storeLogoPath: String = "",
    val currencyName: String = "ليرة سورية",
    val currencySymbol: String = "ل.س",
    val countryCode: String = "963",
    val isTaxEnabled: Boolean = false,
    val taxRate: Double = 0.0,
    val salePrefix: String = "INV-",
    val purchasePrefix: String = "PUR-",
    val paymentPrefix: String = "PAY-",
    val returnPrefix: String = "RET-",
    val numberWidth: Int = 4,
    val invoiceFooter: String = "شكراً لتعاملكم معنا",
    val receiptWidthMm: Int = 80,
    val themeMode: Int = ThemeMode.SYSTEM,
    val isAppLockEnabled: Boolean = false,
    val appPinHash: String = "",
    val isBiometricEnabled: Boolean = false,
    val isDebtRemindersEnabled: Boolean = true,
    val debtReminderDaysBefore: Int = 2,
    val isLowStockAlertsEnabled: Boolean = true,
    val isAutoBackupEnabled: Boolean = true,
    val templateInvoice: String = DEFAULT_TEMPLATE_INVOICE,
    val templateDebtReminder: String = DEFAULT_TEMPLATE_DEBT,
    val templateStatement: String = DEFAULT_TEMPLATE_STATEMENT,
    val templateThanks: String = DEFAULT_TEMPLATE_THANKS
) {
    companion object {
        const val DEFAULT_TEMPLATE_INVOICE =
            "مرحباً {الاسم}،\nفاتورتكم رقم {رقم_الفاتورة} بتاريخ {التاريخ}\nالإجمالي: {الإجمالي}\nالمدفوع: {المدفوع}\nالباقي: {الباقي}\n{المحل} - {الهاتف}"
        const val DEFAULT_TEMPLATE_DEBT =
            "مرحباً {الاسم}،\nنذكّركم بوجود مبلغ مستحق قدره {الرصيد} لدى {المحل}.\nنرجو التكرم بالسداد في أقرب وقت. شكراً لتعاونكم."
        const val DEFAULT_TEMPLATE_STATEMENT =
            "مرحباً {الاسم}،\nمرفق كشف حسابكم لدى {المحل}.\nالرصيد الحالي: {الرصيد}"
        const val DEFAULT_TEMPLATE_THANKS =
            "شكراً لتعاملكم معنا {الاسم} 🌹\n{المحل} - {الهاتف}"
    }
}

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private object Keys {
        val FIRST_RUN = booleanPreferencesKey("first_run")
        val STORE_NAME = stringPreferencesKey("store_name")
        val STORE_PHONE = stringPreferencesKey("store_phone")
        val STORE_ADDRESS = stringPreferencesKey("store_address")
        val STORE_LOGO = stringPreferencesKey("store_logo")
        val CURRENCY_NAME = stringPreferencesKey("currency_name")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val TAX_ENABLED = booleanPreferencesKey("tax_enabled")
        val TAX_RATE = doublePreferencesKey("tax_rate")
        val SALE_PREFIX = stringPreferencesKey("sale_prefix")
        val PURCHASE_PREFIX = stringPreferencesKey("purchase_prefix")
        val PAYMENT_PREFIX = stringPreferencesKey("payment_prefix")
        val RETURN_PREFIX = stringPreferencesKey("return_prefix")
        val NUMBER_WIDTH = intPreferencesKey("number_width")
        val INVOICE_FOOTER = stringPreferencesKey("invoice_footer")
        val RECEIPT_WIDTH = intPreferencesKey("receipt_width")
        val THEME_MODE = intPreferencesKey("theme_mode")
        val LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DEBT_REMINDERS = booleanPreferencesKey("debt_reminders")
        val DEBT_DAYS_BEFORE = intPreferencesKey("debt_days_before")
        val LOW_STOCK_ALERTS = booleanPreferencesKey("low_stock_alerts")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val TPL_INVOICE = stringPreferencesKey("tpl_invoice")
        val TPL_DEBT = stringPreferencesKey("tpl_debt")
        val TPL_STATEMENT = stringPreferencesKey("tpl_statement")
        val TPL_THANKS = stringPreferencesKey("tpl_thanks")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val d = AppSettings()
            AppSettings(
                isFirstRun = p[Keys.FIRST_RUN] ?: d.isFirstRun,
                storeName = p[Keys.STORE_NAME] ?: d.storeName,
                storePhone = p[Keys.STORE_PHONE] ?: d.storePhone,
                storeAddress = p[Keys.STORE_ADDRESS] ?: d.storeAddress,
                storeLogoPath = p[Keys.STORE_LOGO] ?: d.storeLogoPath,
                currencyName = p[Keys.CURRENCY_NAME] ?: d.currencyName,
                currencySymbol = p[Keys.CURRENCY_SYMBOL] ?: d.currencySymbol,
                countryCode = p[Keys.COUNTRY_CODE] ?: d.countryCode,
                isTaxEnabled = p[Keys.TAX_ENABLED] ?: d.isTaxEnabled,
                taxRate = p[Keys.TAX_RATE] ?: d.taxRate,
                salePrefix = p[Keys.SALE_PREFIX] ?: d.salePrefix,
                purchasePrefix = p[Keys.PURCHASE_PREFIX] ?: d.purchasePrefix,
                paymentPrefix = p[Keys.PAYMENT_PREFIX] ?: d.paymentPrefix,
                returnPrefix = p[Keys.RETURN_PREFIX] ?: d.returnPrefix,
                numberWidth = p[Keys.NUMBER_WIDTH] ?: d.numberWidth,
                invoiceFooter = p[Keys.INVOICE_FOOTER] ?: d.invoiceFooter,
                receiptWidthMm = p[Keys.RECEIPT_WIDTH] ?: d.receiptWidthMm,
                themeMode = p[Keys.THEME_MODE] ?: d.themeMode,
                isAppLockEnabled = p[Keys.LOCK_ENABLED] ?: d.isAppLockEnabled,
                appPinHash = p[Keys.PIN_HASH] ?: d.appPinHash,
                isBiometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: d.isBiometricEnabled,
                isDebtRemindersEnabled = p[Keys.DEBT_REMINDERS] ?: d.isDebtRemindersEnabled,
                debtReminderDaysBefore = p[Keys.DEBT_DAYS_BEFORE] ?: d.debtReminderDaysBefore,
                isLowStockAlertsEnabled = p[Keys.LOW_STOCK_ALERTS] ?: d.isLowStockAlertsEnabled,
                isAutoBackupEnabled = p[Keys.AUTO_BACKUP] ?: d.isAutoBackupEnabled,
                templateInvoice = p[Keys.TPL_INVOICE] ?: d.templateInvoice,
                templateDebtReminder = p[Keys.TPL_DEBT] ?: d.templateDebtReminder,
                templateStatement = p[Keys.TPL_STATEMENT] ?: d.templateStatement,
                templateThanks = p[Keys.TPL_THANKS] ?: d.templateThanks
            )
        }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun markFirstRunDone() = context.settingsDataStore.edit { it[Keys.FIRST_RUN] = false }

    suspend fun updateStoreInfo(name: String, phone: String, address: String, logoPath: String, footer: String) {
        context.settingsDataStore.edit {
            it[Keys.STORE_NAME] = name
            it[Keys.STORE_PHONE] = phone
            it[Keys.STORE_ADDRESS] = address
            it[Keys.STORE_LOGO] = logoPath
            it[Keys.INVOICE_FOOTER] = footer
        }
    }

    suspend fun updateCurrency(name: String, symbol: String, countryCode: String) {
        context.settingsDataStore.edit {
            it[Keys.CURRENCY_NAME] = name
            it[Keys.CURRENCY_SYMBOL] = symbol
            it[Keys.COUNTRY_CODE] = countryCode
        }
    }

    suspend fun updateTax(enabled: Boolean, rate: Double) {
        context.settingsDataStore.edit {
            it[Keys.TAX_ENABLED] = enabled
            it[Keys.TAX_RATE] = rate
        }
    }

    suspend fun updateNumbering(sale: String, purchase: String, payment: String, ret: String, width: Int) {
        context.settingsDataStore.edit {
            it[Keys.SALE_PREFIX] = sale
            it[Keys.PURCHASE_PREFIX] = purchase
            it[Keys.PAYMENT_PREFIX] = payment
            it[Keys.RETURN_PREFIX] = ret
            it[Keys.NUMBER_WIDTH] = width.coerceIn(1, 8)
        }
    }

    suspend fun updateReceiptWidth(widthMm: Int) =
        context.settingsDataStore.edit { it[Keys.RECEIPT_WIDTH] = widthMm }

    suspend fun updateThemeMode(mode: Int) =
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode }

    suspend fun setAppLock(pinHash: String, biometric: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.PIN_HASH] = pinHash
            it[Keys.LOCK_ENABLED] = pinHash.isNotBlank()
            it[Keys.BIOMETRIC_ENABLED] = biometric
        }
    }

    suspend fun disableAppLock() {
        context.settingsDataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.LOCK_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun updateNotifications(debtReminders: Boolean, daysBefore: Int, lowStock: Boolean, autoBackup: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.DEBT_REMINDERS] = debtReminders
            it[Keys.DEBT_DAYS_BEFORE] = daysBefore.coerceIn(0, 30)
            it[Keys.LOW_STOCK_ALERTS] = lowStock
            it[Keys.AUTO_BACKUP] = autoBackup
        }
    }

    suspend fun updateTemplates(invoice: String, debt: String, statement: String, thanks: String) {
        context.settingsDataStore.edit {
            it[Keys.TPL_INVOICE] = invoice
            it[Keys.TPL_DEBT] = debt
            it[Keys.TPL_STATEMENT] = statement
            it[Keys.TPL_THANKS] = thanks
        }
    }
}
