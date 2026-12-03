package com.mystore.manager.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mystore.manager.data.datastore.ThemeMode
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.viewmodel.SettingsViewModel
import java.io.File
import java.io.FileOutputStream

@Composable
fun SettingsScreen(
    onOpenAuditLog: () -> Unit,
    onOpenSecuritySettings: (() -> Unit)? = null,
    onOpenBackup: (() -> Unit)? = null,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedMessage by viewModel.savedMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var storePhone by remember(settings.storePhone) { mutableStateOf(settings.storePhone) }
    var storeAddress by remember(settings.storeAddress) { mutableStateOf(settings.storeAddress) }
    var storeLogo by remember(settings.storeLogoPath) { mutableStateOf(settings.storeLogoPath) }
    var footerNotes by remember(settings.invoiceFooter) { mutableStateOf(settings.invoiceFooter) }

    var currencyName by remember(settings.currencyName) { mutableStateOf(settings.currencyName) }
    var currencySymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }
    var countryCode by remember(settings.countryCode) { mutableStateOf(settings.countryCode) }

    var taxEnabled by remember(settings.isTaxEnabled) { mutableStateOf(settings.isTaxEnabled) }
    var taxRateText by remember(settings.taxRate) { mutableStateOf(settings.taxRate.toString()) }

    var salePrefix by remember(settings.salePrefix) { mutableStateOf(settings.salePrefix) }
    var purchasePrefix by remember(settings.purchasePrefix) { mutableStateOf(settings.purchasePrefix) }
    var receiptWidth by remember(settings.receiptWidthMm) { mutableIntStateOf(settings.receiptWidthMm) }

    var tplInvoice by remember(settings.templateInvoice) { mutableStateOf(settings.templateInvoice) }
    var tplDebt by remember(settings.templateDebtReminder) { mutableStateOf(settings.templateDebtReminder) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
                val dest = File(imagesDir, "store_logo.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                }
                storeLogo = dest.absolutePath
            }
        }
    }

    LaunchedEffect(savedMessage) {
        savedMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "الإعدادات", onBack = onBack) },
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
            // روابط الأمان والنسخ الاحتياطي وسجل العمليات
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column {
                    ListItem(
                        headlineContent = { Text("سجل العمليات (Audit Log)", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("عرض كل الحركات والتعديلات المسجلة") },
                        leadingContent = { Icon(Icons.Filled.History, contentDescription = null) },
                        modifier = Modifier.clickable { onOpenAuditLog() }
                    )
                    if (onOpenSecuritySettings != null) {
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text("قفل التطبيق والبصمة", fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text(if (settings.isAppLockEnabled) "مفعّل" else "معطّل") },
                            leadingContent = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            modifier = Modifier.clickable { onOpenSecuritySettings() }
                        )
                    }
                    if (onOpenBackup != null) {
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text("النسخ الاحتياطي والاستعادة", fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text("تصدير واستيراد قاعدة البيانات") },
                            leadingContent = { Icon(Icons.Filled.Backup, contentDescription = null) },
                            modifier = Modifier.clickable { onOpenBackup() }
                        )
                    }
                }
            }

            // المظهر
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("المظهر (الوضع الليلي)", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.updateThemeMode(ThemeMode.SYSTEM) },
                            label = { Text("تلقائي") }
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.updateThemeMode(ThemeMode.LIGHT) },
                            label = { Text("فاتح") }
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.updateThemeMode(ThemeMode.DARK) },
                            label = { Text("ليلي") }
                        )
                    }
                }
            }

            // بيانات المحل
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("بيانات المحل والفاتورة", fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (storeLogo.isNotBlank() && File(storeLogo).exists()) {
                            AsyncImage(
                                model = File(storeLogo),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                            )
                        }
                        OutlinedButton(onClick = { logoPickerLauncher.launch("image/*") }) {
                            Icon(Icons.Filled.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (storeLogo.isBlank()) "اختيار شعار المحل" else "تغيير الشعار")
                        }
                    }
                    OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("اسم المحل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = storePhone, onValueChange = { storePhone = it }, label = { Text("هاتف المحل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("العنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = footerNotes, onValueChange = { footerNotes = it }, label = { Text("تذييل الفاتورة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.updateStoreInfo(storeName, storePhone, storeAddress, storeLogo, footerNotes) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ بيانات المحل")
                    }
                }
            }

            // العملة ورمز الدولة
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("العملة وواتساب", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = currencyName, onValueChange = { currencyName = it }, label = { Text("اسم العملة") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = currencySymbol, onValueChange = { currencySymbol = it }, label = { Text("الرمز") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    OutlinedTextField(value = countryCode, onValueChange = { countryCode = it }, label = { Text("رمز الدولة الافتراضي لواتساب (مثل 963)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.updateCurrency(currencyName, currencySymbol, countryCode) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ العملة") }
                }
            }

            // الضريبة والترقيم ومقاس الطباعة
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الضريبة والترقيم والطابعة", fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تفعيل الضريبة تلقائياً")
                        Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                    }
                    if (taxEnabled) {
                        LabeledNumberField(
                            value = taxRateText,
                            onValueChange = { taxRateText = it },
                            label = "نسبة الضريبة (%)",
                            allowDecimal = true
                        )
                    }
                    Button(
                        onClick = { viewModel.updateTax(taxEnabled, taxRateText.toDoubleOrNull() ?: 0.0) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ الضريبة") }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = salePrefix, onValueChange = { salePrefix = it }, label = { Text("بادئة البيع") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = purchasePrefix, onValueChange = { purchasePrefix = it }, label = { Text("بادئة الشراء") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = { viewModel.updateNumbering(salePrefix, purchasePrefix, settings.paymentPrefix, settings.returnPrefix, settings.numberWidth) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ بادئات الفواتير") }

                    Text("مقاس ورق الإيصال الحراري:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = receiptWidth == 58,
                            onClick = {
                                receiptWidth = 58
                                viewModel.updateReceiptWidth(58)
                            },
                            label = { Text("58mm") }
                        )
                        FilterChip(
                            selected = receiptWidth == 80,
                            onClick = {
                                receiptWidth = 80
                                viewModel.updateReceiptWidth(80)
                            },
                            label = { Text("80mm") }
                        )
                    }
                }
            }

            // قوالب رسائل واتساب
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("قوالب رسائل واتساب", fontWeight = FontWeight.Bold)
                    Text(
                        "المتغيرات المتاحة: {الاسم}، {رقم_الفاتورة}، {التاريخ}، {الإجمالي}، {المدفوع}، {الباقي}، {الرصيد}، {المحل}، {الهاتف}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = tplInvoice, onValueChange = { tplInvoice = it }, label = { Text("قالب رسالة الفاتورة") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tplDebt, onValueChange = { tplDebt = it }, label = { Text("قالب تذكير الدين") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.updateTemplates(tplInvoice, tplDebt, settings.templateStatement, settings.templateThanks) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("حفظ القوالب") }
                }
            }
        }
    }
}
