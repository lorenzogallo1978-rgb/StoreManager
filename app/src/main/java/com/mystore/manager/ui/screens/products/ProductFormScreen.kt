package com.mystore.manager.ui.screens.products

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.ProductUnit
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.ProductsViewModel
import java.io.File
import java.io.FileOutputStream

@Composable
fun ProductFormScreen(
    productId: Long,
    currencySymbol: String = "ل.س",
    scannedBarcode: String? = null,
    onConsumeScannedBarcode: () -> Unit = {},
    onOpenScanner: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProductsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedProduct by viewModel.selectedProduct.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val isEdit = productId > 0L

    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var categoryId by remember { mutableLongStateOf(DatabaseSeeder.DEFAULT_CATEGORY_ID) }
    var unit by remember { mutableStateOf(ProductUnit.PIECE) }
    var buyPriceInput by remember { mutableStateOf("") }
    var sellPriceInput by remember { mutableStateOf("") }
    var wholesalePriceInput by remember { mutableStateOf("") }
    var initialStockInput by remember { mutableStateOf("0") }
    var minAlertInput by remember { mutableStateOf("5") }
    var imagePath by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var initializedForId by remember { mutableLongStateOf(-1L) }

    var showAdjustStockDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    val movements = remember(productId) {
        if (isEdit) viewModel.stockMovementsPaged(productId) else null
    }?.collectAsLazyPagingItems()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
                val destFile = File(imagesDir, "prod_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                imagePath = destFile.absolutePath
            }
        }
    }

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    LaunchedEffect(selectedProduct, productId) {
        if (isEdit && selectedProduct != null && initializedForId != selectedProduct!!.id) {
            val p = selectedProduct!!
            initializedForId = p.id
            name = p.name
            barcode = p.barcode ?: ""
            categoryId = p.categoryId
            unit = p.unit
            buyPriceInput = p.buyPrice.toString()
            sellPriceInput = p.sellPrice.toString()
            wholesalePriceInput = if (p.wholesalePrice > 0L) p.wholesalePrice.toString() else ""
            initialStockInput = QuantityUtils.toDisplayNumberOnly(p.stockQuantity)
            minAlertInput = QuantityUtils.toDisplayNumberOnly(p.minAlertQuantity)
            imagePath = p.imagePath
            notes = p.notes
        }
    }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            barcode = scannedBarcode
            onConsumeScannedBarcode()
        }
    }

    LaunchedEffect(uiMessage) {
        uiMessage.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            StoreTopBar(
                title = if (isEdit) "تعديل منتج" else "إضافة منتج جديد",
                onBack = onBack,
                actions = {
                    if (isEdit) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // صورة المنتج
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!imagePath.isNullOrBlank() && File(imagePath!!).exists()) {
                    AsyncImage(
                        model = File(imagePath!!),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                OutlinedButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imagePath == null) "إضافة صورة (اختياري)" else "تغيير الصورة")
                }
                if (imagePath != null) {
                    TextButton(onClick = { imagePath = null }) {
                        Text("إزالة", color = LossRed)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم المنتج *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = { Text("الباركود (اختياري)") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "مسح")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // التصنيف والوحدة
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = categoryDropdownExpanded,
                    onExpandedChange = { categoryDropdownExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    val selectedCatName = categories.firstOrNull { it.id == categoryId }?.name ?: "عام"
                    OutlinedTextField(
                        value = selectedCatName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("التصنيف") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    categoryId = cat.id
                                    categoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = unitDropdownExpanded,
                    onExpandedChange = { unitDropdownExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = unit.title,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("الوحدة") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = unitDropdownExpanded,
                        onDismissRequest = { unitDropdownExpanded = false }
                    ) {
                        ProductUnit.entries.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(u.title) },
                                onClick = {
                                    unit = u
                                    unitDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // الأسعار
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabeledNumberField(
                    value = buyPriceInput,
                    onValueChange = { buyPriceInput = it },
                    label = "سعر الشراء",
                    suffix = currencySymbol,
                    modifier = Modifier.weight(1f)
                )
                LabeledNumberField(
                    value = sellPriceInput,
                    onValueChange = { sellPriceInput = it },
                    label = "سعر البيع (مفرد)",
                    suffix = currencySymbol,
                    modifier = Modifier.weight(1f)
                )
            }

            LabeledNumberField(
                value = wholesalePriceInput,
                onValueChange = { wholesalePriceInput = it },
                label = "سعر الجملة (اختياري)",
                suffix = currencySymbol
            )

            // المخزون وحد التنبيه
            if (isEdit && selectedProduct != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("الكمية الحالية في المخزون", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = QuantityUtils.toDisplay(selectedProduct!!.stockQuantity, unit.title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(onClick = { showAdjustStockDialog = true }) {
                            Icon(Icons.Filled.Inventory, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("جرد وتسوية")
                        }
                    }
                }
            } else {
                LabeledNumberField(
                    value = initialStockInput,
                    onValueChange = { initialStockInput = it },
                    label = "الكمية الافتتاحية",
                    suffix = unit.title,
                    allowDecimal = true
                )
            }

            LabeledNumberField(
                value = minAlertInput,
                onValueChange = { minAlertInput = it },
                label = "حد التنبيه للنواقص",
                suffix = unit.title,
                allowDecimal = true
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات (اختياري)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val entity = ProductEntity(
                        id = if (isEdit) productId else 0L,
                        name = name,
                        barcode = barcode.takeIf { it.isNotBlank() },
                        categoryId = categoryId,
                        unit = unit,
                        buyPrice = MoneyUtils.parseToLong(buyPriceInput),
                        sellPrice = MoneyUtils.parseToLong(sellPriceInput),
                        wholesalePrice = MoneyUtils.parseToLong(wholesalePriceInput),
                        stockQuantity = if (isEdit && selectedProduct != null) {
                            selectedProduct!!.stockQuantity
                        } else {
                            QuantityUtils.parseFromInput(initialStockInput)
                        },
                        minAlertQuantity = QuantityUtils.parseFromInput(minAlertInput),
                        imagePath = imagePath,
                        notes = notes
                    )
                    viewModel.saveProduct(entity) { onBack() }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isEdit) "حفظ التعديلات" else "حفظ المنتج", fontWeight = FontWeight.Bold)
            }

            // سجل حركات المخزون للمنتج
            if (isEdit && movements != null && movements.itemCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "حركة المخزون",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val count = minOf(movements.itemCount, 15)
                        for (i in 0 until count) {
                            val mv = movements[i] ?: continue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${mv.type.title} (${if (mv.quantity >= 0) "+" else ""}${QuantityUtils.toDisplayNumberOnly(mv.quantity)})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (mv.quantity >= 0) ProfitGreen else LossRed
                                    )
                                    Text(
                                        text = "${DateUtils.formatDateTime(mv.date)} · ${mv.notes}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "الرصيد: ${QuantityUtils.toDisplayNumberOnly(mv.balanceAfter)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (i < count - 1) HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (showAdjustStockDialog && selectedProduct != null) {
        AdjustStockDialog(
            currentQty = selectedProduct!!.stockQuantity,
            unitTitle = unit.title,
            onConfirm = { newQty, reason ->
                viewModel.adjustStock(selectedProduct!!.id, newQty, reason)
                showAdjustStockDialog = false
            },
            onDismiss = { showAdjustStockDialog = false }
        )
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "حذف المنتج",
            message = "هل تريد حذف المنتج (${name})؟ سيتم إخفاؤه من القوائم مع الحفاظ على سجل الفواتير السابقة.",
            confirmText = "حذف",
            onConfirm = { viewModel.deleteProduct(productId) { onBack() } },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun AdjustStockDialog(
    currentQty: Long,
    unitTitle: String,
    onConfirm: (Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var actualQtyInput by remember { mutableStateOf(QuantityUtils.toDisplayNumberOnly(currentQty)) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جرد وتسوية المخزون", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الكمية المسجلة: ${QuantityUtils.toDisplay(currentQty, unitTitle)}")
                LabeledNumberField(
                    value = actualQtyInput,
                    onValueChange = { actualQtyInput = it },
                    label = "الكمية الفعلية بعد الجرد",
                    suffix = unitTitle,
                    allowDecimal = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("السبب (تالف، جرد دوري، فرق...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = QuantityUtils.parseFromInput(actualQtyInput)
                onConfirm(parsed, reason)
            }) {
                Text("اعتماد التسوية")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
