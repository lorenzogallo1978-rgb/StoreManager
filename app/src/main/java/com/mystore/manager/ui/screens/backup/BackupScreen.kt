package com.mystore.manager.ui.screens.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.backup.BackupFileInfo
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.SecurityAndBackupViewModel

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: SecurityAndBackupViewModel = hiltViewModel()
) {
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var restoreTarget by remember { mutableStateOf<BackupFileInfo?>(null) }
    var deleteTarget by remember { mutableStateOf<BackupFileInfo?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromUri(uri)
        }
    }

    LaunchedEffect(message) {
        message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "النسخ الاحتياطي والبيانات", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "حماية بيانات المحل",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "أنشئ نسخة احتياطية وشاركها على Google Drive أو تيليغرام أو جهاز آخر لضمان عدم ضياع بياناتك.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { viewModel.createManualBackup() },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إنشاء نسخة احتياطية الآن")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { filePickerLauncher.launch("*/*") },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Restore, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("استيراد ملف")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.exportAllDataZip() },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Archive, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تصدير CSV")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "النسخ المحفوظة على الهاتف (${backups.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (backups.isEmpty()) {
                    item {
                        BoxEmptyCard()
                    }
                } else {
                    items(backups, key = { it.name }) { item ->
                        BackupFileCard(
                            info = item,
                            onShare = { viewModel.shareBackup(item.file) },
                            onRestore = { restoreTarget = item },
                            onDelete = { deleteTarget = item }
                        )
                    }
                }
            }
        }
    }

    restoreTarget?.let { target ->
        ConfirmActionDialog(
            title = "تأكيد استعادة النسخة",
            message = "سيتم استبدال كل البيانات الحالية بالنسخة (${target.name}) وإعادة تشغيل التطبيق.\n(سيتم حفظ نسخة أمان من بياناتك الحالية قبل الاستبدال).",
            confirmText = "استعادة الآن",
            isDestructive = false,
            onConfirm = { viewModel.restoreFromBackupFile(target.file) },
            onDismiss = { restoreTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmActionDialog(
            title = "حذف نسخة احتياطية",
            message = "هل تريد حذف الملف (${target.name})؟",
            confirmText = "حذف",
            onConfirm = { viewModel.deleteBackup(target.file) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun BoxEmptyCard() {
    Column(modifier = Modifier.fillMaxWidth().height(200.dp)) {
        EmptyStateView(
            icon = Icons.Filled.Backup,
            title = "لا توجد نسخ احتياطية بعد",
            subtitle = "اضغط (إنشاء نسخة احتياطية الآن) لحفظ أول نسخة"
        )
    }
}

@Composable
private fun BackupFileCard(
    info: BackupFileInfo,
    onShare: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val sizeKb = (info.sizeBytes / 1024L).coerceAtLeast(1L)
    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = (if (info.isAutomatic) InfoBlue else ProfitGreen).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (info.isAutomatic) "تلقائي" else "يدوي",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (info.isAutomatic) InfoBlue else ProfitGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${sizeKb} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(info.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = DateUtils.formatDateTime(info.modifiedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = InfoBlue)
            }
            IconButton(onClick = onRestore) {
                Icon(Icons.Filled.Restore, contentDescription = "استعادة", tint = DebtOrange)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
            }
        }
    }
}
