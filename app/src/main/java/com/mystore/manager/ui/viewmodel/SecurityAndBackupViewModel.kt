package com.mystore.manager.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.backup.BackupFileInfo
import com.mystore.manager.backup.BackupManager
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.domain.repository.AuditRepository
import com.mystore.manager.notifications.WorkScheduler
import com.mystore.manager.security.BiometricHelper
import com.mystore.manager.security.PinManager
import com.mystore.manager.share.ShareHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SecurityAndBackupViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val pinManager: PinManager,
    private val biometricHelper: BiometricHelper,
    private val backupManager: BackupManager,
    private val shareHelper: ShareHelper,
    private val auditRepository: AuditRepository,
    private val workScheduler: WorkScheduler
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _backups = MutableStateFlow<List<BackupFileInfo>>(emptyList())
    val backups: StateFlow<List<BackupFileInfo>> = _backups.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refreshBackups()
    }

    // ==================== الأمان (PIN + البصمة) ====================

    fun canUseBiometrics(context: Context): Boolean = biometricHelper.canUseBiometrics(context)

    fun verifyPin(enteredPin: String): Boolean {
        return pinManager.verifyPin(enteredPin, settings.value.appPinHash)
    }

    fun enableOrUpdatePin(pin: String, confirmPin: String, enableBiometric: Boolean): Boolean {
        if (!pinManager.isValidPinFormat(pin)) {
            _message.value = "رمز PIN يجب أن يتكوّن من 4 إلى 8 أرقام"
            return false
        }
        if (pin != confirmPin) {
            _message.value = "الرمزان غير متطابقين"
            return false
        }
        viewModelScope.launch {
            val hash = pinManager.hashPin(pin)
            settingsDataStore.setAppLock(hash, enableBiometric)
            auditRepository.log("تحديث الأمان", "الإعدادات", details = "تم تفعيل/تحديث رمز قفل التطبيق")
            _message.value = "تم تفعيل قفل التطبيق بنجاح"
        }
        return true
    }

    fun toggleBiometric(enabled: Boolean) {
        viewModelScope.launch {
            val currentHash = settings.value.appPinHash
            if (currentHash.isBlank()) {
                _message.value = "فعّل رمز PIN أولاً قبل تفعيل البصمة"
                return@launch
            }
            settingsDataStore.setAppLock(currentHash, enabled)
            _message.value = if (enabled) "تم تفعيل الدخول بالبصمة" else "تم إيقاف الدخول بالبصمة"
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            settingsDataStore.disableAppLock()
            auditRepository.log("تحديث الأمان", "الإعدادات", details = "تم إلغاء قفل التطبيق")
            _message.value = "تم إلغاء قفل التطبيق"
        }
    }

    // ==================== الإشعارات والنسخ التلقائي ====================

    fun updateNotificationSettings(
        debtReminders: Boolean,
        daysBefore: Int,
        lowStock: Boolean,
        autoBackup: Boolean
    ) {
        viewModelScope.launch {
            settingsDataStore.updateNotifications(debtReminders, daysBefore, lowStock, autoBackup)
            workScheduler.scheduleAll()
            _message.value = "تم حفظ إعدادات التنبيهات والنسخ التلقائي"
        }
    }

    fun testNotificationsNow() {
        workScheduler.runNotificationsNow()
        _message.value = "تم تشغيل فحص الديون والنواقص في الخلفية"
    }

    // ==================== النسخ الاحتياطي والاستعادة ====================

    fun refreshBackups() {
        _backups.value = backupManager.listBackups()
    }

    fun createManualBackup() {
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = backupManager.createBackup(isAutomatic = false)) {
                is AppResult.Success -> {
                    refreshBackups()
                    auditRepository.log("نسخ احتياطي", "النظام", details = "إنشاء نسخة احتياطية: ${res.data.name}")
                    _message.value = "تم إنشاء النسخة الاحتياطية بنجاح"
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun shareBackup(file: File) {
        val res = shareHelper.shareFile(file, "application/octet-stream", "مشاركة النسخة الاحتياطية")
        if (res is AppResult.Error) _message.value = res.message
    }

    fun deleteBackup(file: File) {
        when (val res = backupManager.deleteBackup(file)) {
            is AppResult.Success -> {
                refreshBackups()
                _message.value = "تم حذف النسخة الاحتياطية"
            }
            is AppResult.Error -> _message.value = res.message
        }
    }

    fun restoreFromBackupFile(file: File) {
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = backupManager.restoreFromFile(file)) {
                is AppResult.Success -> backupManager.restartApp()
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = backupManager.restoreFromUri(uri)) {
                is AppResult.Success -> backupManager.restartApp()
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun exportAllDataZip() {
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = backupManager.exportAllDataAsZip()) {
                is AppResult.Success -> {
                    shareHelper.shareFile(res.data, "application/zip", "تصدير جميع بيانات المحل")
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
