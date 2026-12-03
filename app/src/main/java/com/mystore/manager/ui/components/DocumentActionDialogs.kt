package com.mystore.manager.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mystore.manager.pdf.PdfPaperFormat
import com.mystore.manager.share.WhatsAppApp

/**
 * حوار اختيار مقاس ملف PDF (A4 أو إيصال حراري 80mm / 58mm).
 */
@Composable
fun PdfFormatPickerDialog(
    defaultFormat: PdfPaperFormat = PdfPaperFormat.A4,
    onConfirm: (PdfPaperFormat) -> Unit,
    onShareGeneral: (PdfPaperFormat) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(defaultFormat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
        title = { Text("اختر مقاس الفاتورة PDF", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PdfPaperFormat.entries.forEach { format ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = format }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == format,
                            onClick = { selected = format }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(format.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(selected)
                onDismiss()
            }) {
                Text("عرض PDF")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    onShareGeneral(selected)
                    onDismiss()
                }) {
                    Text("مشاركة")
                }
                TextButton(onClick = onDismiss) {
                    Text("إلغاء")
                }
            }
        }
    )
}

/**
 * حوار خيارات إرسال الفاتورة عبر واتساب أو SMS أو المشاركة العامة.
 */
@Composable
fun SendInvoiceOptionsDialog(
    installedWhatsAppApps: List<WhatsAppApp>,
    defaultPdfFormat: PdfPaperFormat = PdfPaperFormat.A4,
    onSendWhatsAppText: (WhatsAppApp?) -> Unit,
    onSendWhatsAppPdf: (PdfPaperFormat, WhatsAppApp?) -> Unit,
    onSendSms: () -> Unit,
    onShareGeneralPdf: (PdfPaperFormat) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedApp by remember { mutableStateOf(installedWhatsAppApps.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Share, contentDescription = null) },
        title = { Text("إرسال الفاتورة", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (installedWhatsAppApps.size > 1) {
                    Text(
                        text = "اختر تطبيق واتساب:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        installedWhatsAppApps.forEach { app ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { selectedApp = app }
                            ) {
                                RadioButton(
                                    selected = selectedApp == app,
                                    onClick = { selectedApp = app }
                                )
                                Text(app.title, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }

                ListItem(
                    headlineContent = { Text("رسالة نصية لرقم العميل (واتساب)") },
                    supportingContent = { Text("يفتح محادثة العميل مباشرة بملخص الفاتورة") },
                    leadingContent = { Icon(Icons.Filled.Chat, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onSendWhatsAppText(selectedApp)
                        onDismiss()
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("إرسال ملف PDF عبر واتساب (A4)") },
                    supportingContent = { Text("مشاركة الفاتورة كاملة بصيغة PDF") },
                    leadingContent = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onSendWhatsAppPdf(PdfPaperFormat.A4, selectedApp)
                        onDismiss()
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("إرسال إيصال حراري PDF عبر واتساب") },
                    supportingContent = { Text("مقاس ${defaultPdfFormat.title}") },
                    leadingContent = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onSendWhatsAppPdf(defaultPdfFormat, selectedApp)
                        onDismiss()
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("إرسال رسالة قصيرة (SMS)") },
                    leadingContent = { Icon(Icons.Filled.Sms, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onSendSms()
                        onDismiss()
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("مشاركة عبر تطبيقات أخرى") },
                    leadingContent = { Icon(Icons.Filled.Share, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onShareGeneralPdf(PdfPaperFormat.A4)
                        onDismiss()
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "تنبيه: أنظمة أندرويد تتطلب ضغطك على زر الإرسال داخل واتساب لإتمام الإرسال.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

/**
 * حوار تعديل نص تذكير الدين قبل إرساله عبر واتساب.
 */
@Composable
fun DebtReminderMessageDialog(
    customerName: String,
    initialMessage: String,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var messageText by remember(initialMessage) { mutableStateOf(initialMessage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Chat, contentDescription = null) },
        title = { Text("تذكير سداد: $customerName", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("نص الرسالة (قابل للتعديل)") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "سيتم فتح محادثة العميل على واتساب مع هذه الرسالة، واضغط إرسال لتأكيدها.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSend(messageText)
                    onDismiss()
                },
                enabled = messageText.isNotBlank()
            ) {
                Text("فتح واتساب")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
