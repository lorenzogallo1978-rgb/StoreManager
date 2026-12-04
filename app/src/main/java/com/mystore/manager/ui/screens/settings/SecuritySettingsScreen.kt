package com.mystore.manager.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.SecurityAndBackupViewModel

@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
    viewModel: SecurityAndBackupViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val canBiometric = remember(context) { viewModel.canUseBiometrics(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showDisableConfirm by remember { mutableStateOf(false) }

    var debtReminders by remember(settings.isDebtRemindersEnabled) {
        mutableStateOf(settings.isDebtRemindersEnabled)
    }
    var daysBeforeText by remember(settings.debtReminderDaysBefore) {
        mutableStateOf(settings.debtReminderDaysBefore.toString())
    }
    var lowStockAlerts by remember(settings.isLowStockAlertsEnabled) {
        mutableStateOf(settings.isLowStockAlertsEnabled)
    }
    var autoBackup by remember(settings.isAutoBackupEnabled) {
        mutableStateOf(settings.isAutoBackupEnabled)
    }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    LaunchedEffect(message) {
        message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "الأمان والتنبيهات", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // بطاقة القفل والبصمة
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("قفل التطبيق برمز PIN", fontWeight = FontWeight.Bold)
                            Text(
                                text = if (settings.isAppLockEnabled) "مفعّل" else "معطّل",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (settings.isAppLockEnabled) ProfitGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (settings.isAppLockEnabled) "تغيير رمز PIN" else "تفعيل قفل PIN")
                        }
                        if (settings.isAppLockEnabled) {
                            OutlinedButton(
                                onClick = { showDisableConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LossRed)
                            ) {
                                Text("إلغاء القفل")
                            }
                        }
                    }

                    if (settings.isAppLockEnabled && canBiometric) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("الدخول بالبصمة")
                            }
                            Switch(
                                checked = settings.isBiometricEnabled,
                                onCheckedChange = viewModel::toggleBiometric
                            )
                        }
                    }
                }
            }

            // بطاقة الإشعارات والنسخ الاحتياطي التلقائي
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("التنبيهات الدورية والنسخ التلقائي", fontWeight = FontWeight.Bold)
                    }

                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("السماح بالإشعارات (أندرويد 13+)")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تذكير بمواعيد استحقاق الديون")
                        Switch(checked = debtReminders, onCheckedChange = { debtReminders = it })
                    }

                    if (debtReminders) {
                        LabeledNumberField(
                            value = daysBeforeText,
                            onValueChange = { daysBeforeText = it },
                            label = "التذكير قبل الموعد بـ (أيام)"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تنبيه نواقص المخزون يومياً")
                        Switch(checked = lowStockAlerts, onCheckedChange = { lowStockAlerts = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("نسخ احتياطي تلقائي يومياً")
                        Switch(checked = autoBackup, onCheckedChange = { autoBackup = it })
                    }

                    Button(
                        onClick = {
                            viewModel.updateNotificationSettings(
                                debtReminders = debtReminders,
                                daysBefore = daysBeforeText.toIntOrNull() ?: 2,
                                lowStock = lowStockAlerts,
                                autoBackup = autoBackup
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ إعدادات التنبيهات")
                    }

                    OutlinedButton(
                        onClick = {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.testNotificationsNow()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("فحص وإرسال التنبيهات الآن")
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        SetPinDialog(
            canUseBiometric = canBiometric,
            initialBiometric = settings.isBiometricEnabled,
            onSave = { pin, confirm, bio ->
                if (viewModel.enableOrUpdatePin(pin, confirm, bio)) {
                    showPinDialog = false
                }
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showDisableConfirm) {
        ConfirmActionDialog(
            title = "إلغاء قفل التطبيق",
            message = "هل تريد إلغاء رمز القفل والبصمة؟ سيتمكن أي شخص لديه الهاتف من فتح التطبيق.",
            confirmText = "نعم، إلغاء القفل",
            onConfirm = { viewModel.disableAppLock() },
            onDismiss = { showDisableConfirm = false }
        )
    }
}

@Composable
private fun SetPinDialog(
    canUseBiometric: Boolean,
    initialBiometric: Boolean,
    onSave: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var enableBio by remember { mutableStateOf(initialBiometric && canUseBiometric) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعيين رمز PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(8)
                        pin = digits
                    },
                    label = { Text("الرمز الجديد (4 إلى 8 أرقام)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(8)
                        confirmPin = digits
                    },
                    label = { Text("تأكيد الرمز") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (canUseBiometric) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("السماح بالبصمة أيضاً")
                        Switch(checked = enableBio, onCheckedChange = { enableBio = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(pin, confirmPin, enableBio) }) {
                Text("حفظ الرمز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
