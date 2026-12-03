package com.mystore.manager.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mystore.manager.printing.PairedPrinterDevice

/**
 * حوار اختيار طابعة البلوتوث الحرارية المقترنة وإرسال أمر الطباعة.
 * يتعامل تلقائياً مع إذن BLUETOOTH_CONNECT المطلوب في أندرويد 12 وما فوق.
 */
@Composable
fun BluetoothPrinterDialog(
    hasPermission: Boolean,
    pairedPrinters: List<PairedPrinterDevice>,
    receiptWidthMm: Int,
    onRequestRefresh: () -> Unit,
    onSelectPrinter: (PairedPrinterDevice) -> Unit,
    onDismiss: () -> Unit
) {
    var permissionGranted by remember { mutableStateOf(hasPermission) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) onRequestRefresh()
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            onRequestRefresh()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Print, contentDescription = null) },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("طباعة بلوتوث (${receiptWidthMm}mm)", fontWeight = FontWeight.Bold)
                if (permissionGranted) {
                    IconButton(onClick = onRequestRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث")
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        text = "إذن البلوتوث مطلوب للوصول إلى الطابعات الحرارية المقترنة بالهاتف.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("منح إذن البلوتوث")
                    }
                } else if (pairedPrinters.isEmpty()) {
                    Text(
                        text = "لا توجد طابعات مقترنة.\nافتح إعدادات البلوتوث في هاتفك، اقترن بالطابعة الحرارية، ثم اضغط تحديث.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("اختر الطابعة:", style = MaterialTheme.typography.labelLarge)
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(pairedPrinters, key = { it.address }) { printer ->
                            ListItem(
                                headlineContent = { Text(printer.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(printer.address) },
                                leadingContent = { Icon(Icons.Filled.Bluetooth, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectPrinter(printer)
                                        onDismiss()
                                    }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
