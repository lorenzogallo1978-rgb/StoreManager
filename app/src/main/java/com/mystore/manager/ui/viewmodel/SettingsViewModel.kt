package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.domain.repository.AuditRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    auditRepository: AuditRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val auditLogsPaged: Flow<PagingData<AuditLogEntity>> =
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
            auditRepository.getLogsPaged()
        }.flow.cachedIn(viewModelScope)

    private val _savedMessage = MutableStateFlow<String?>(null)
    val savedMessage: StateFlow<String?> = _savedMessage.asStateFlow()

    fun updateStoreInfo(name: String, phone: String, address: String, logoPath: String, footer: String) {
        viewModelScope.launch {
            settingsDataStore.updateStoreInfo(name.trim(), phone.trim(), address.trim(), logoPath, footer.trim())
            _savedMessage.value = "تم حفظ بيانات المحل"
        }
    }

    fun updateCurrency(name: String, symbol: String, countryCode: String) {
        viewModelScope.launch {
            settingsDataStore.updateCurrency(name.trim(), symbol.trim(), countryCode.trim())
            _savedMessage.value = "تم تحديث إعدادات العملة"
        }
    }

    fun updateTax(enabled: Boolean, rate: Double) {
        viewModelScope.launch {
            settingsDataStore.updateTax(enabled, rate.coerceIn(0.0, 100.0))
            _savedMessage.value = "تم حفظ إعدادات الضريبة"
        }
    }

    fun updateNumbering(sale: String, purchase: String, payment: String, ret: String, width: Int) {
        viewModelScope.launch {
            settingsDataStore.updateNumbering(sale.trim(), purchase.trim(), payment.trim(), ret.trim(), width)
            _savedMessage.value = "تم حفظ إعدادات الترقيم"
        }
    }

    fun updateReceiptWidth(widthMm: Int) {
        viewModelScope.launch {
            settingsDataStore.updateReceiptWidth(widthMm)
            _savedMessage.value = "تم حفظ مقاس الورق الحراري"
        }
    }

    fun updateThemeMode(mode: Int) {
        viewModelScope.launch {
            settingsDataStore.updateThemeMode(mode)
        }
    }

    fun updateNotifications(debtReminders: Boolean, daysBefore: Int, lowStock: Boolean, autoBackup: Boolean) {
        viewModelScope.launch {
            settingsDataStore.updateNotifications(debtReminders, daysBefore, lowStock, autoBackup)
            _savedMessage.value = "تم حفظ إعدادات التنبيهات والنسخ الاحتياطي"
        }
    }

    fun updateTemplates(invoice: String, debt: String, statement: String, thanks: String) {
        viewModelScope.launch {
            settingsDataStore.updateTemplates(invoice, debt, statement, thanks)
            _savedMessage.value = "تم حفظ قوالب رسائل واتساب"
        }
    }

    fun clearMessage() {
        _savedMessage.value = null
    }
}
