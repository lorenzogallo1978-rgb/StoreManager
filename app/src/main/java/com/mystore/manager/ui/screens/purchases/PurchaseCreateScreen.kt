package com.mystore.manager.ui.screens.purchases

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.model.PurchaseCartItem
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.SearchBarField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.viewmodel.PurchasesViewModel

@Composable
fun PurchaseCreateScreen(
    currencySymbol: String = "ل.س",
    scannedBarcode: String? = null,
    onConsumeScannedBarcode: () -> Unit = {},
    onOpenScanner: () -> Unit,
    onInvoiceSaved: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: PurchasesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val cashAccounts by viewModel.cashAccounts.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showSupplierPicker by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            viewModel.addProductByBarcode(scannedBarcode)
            onConsumeScannedBarcode()
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.savedInvoiceId) {
        state.savedInvoiceId?.let { id ->
            viewModel.startNewInvoice()
            showCheckoutDialog = false
            onInvoiceSaved(id)
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "فاتورة شراء جديدة", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // اختيار المورد
            Surface(
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSupplierPicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = InfoBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("المورد *", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = state.selectedSupplier?.name ?: "اضغط لاختيار المورد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (state.selectedSupplier == null) "اختيار" else "تغيير",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            SearchBarField(
                query = searchQuery,
                onQueryChange = { q ->
                    searchQuery = q
                    viewModel.searchProducts(q)
                },
                placeholder = "أضف منتجاً للشراء بالاسم أو الباركود...",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                trailingExtra = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "مسح الباركود")
                    }
                }
            )

            if (searchQuery.isNotBlank() && state.searchResults.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(170.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    LazyColumn {
                        items(state.searchResults, key = { it.id }) { prod ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.addProductToCart(prod)
                                        searchQuery = ""
                                    }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(prod.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "آخر شراء: ${MoneyUtils.format(prod.buyPrice, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            if (state.items.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.AddShoppingCart,
                    title = "لا توجد أصناف",
                    subtitle = "اختر المورد ثم أضف البضاعة المشتراة لحساب المتوسط المرجّح تلقائياً",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(state.items) { idx, item ->
                        PurchaseCartRow(
                            item = item,
                            currencySymbol = currencySymbol,
                            onEdit = { editingIndex = idx },
                            onRemove = { viewModel.removeItem(idx) }
                        )
                    }
                }
            }

            Surface(tonalElevation = 4.dp, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("إجمالي فاتورة الشراء", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = MoneyUtils.format(state.totalAmount, currencySymbol),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = InfoBlue
                        )
                    }
                    Button(
                        onClick = { showCheckoutDialog = true },
                        enabled = state.items.isNotEmpty() && !state.isSaving,
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ الشراء", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showSupplierPicker) {
        SupplierPickerDialog(
            suppliers = suppliers,
            onSelect = {
                viewModel.selectSupplier(it)
                showSupplierPicker = false
            },
            onDismiss = { showSupplierPicker = false }
        )
    }

    if (editingIndex in state.items.indices) {
        val item = state.items[editingIndex]
        EditPurchaseItemDialog(
            item = item,
            currencySymbol = currencySymbol,
            onConfirm = { qty, price ->
                viewModel.updateItem(editingIndex, qty, price)
                editingIndex = -1
            },
            onDismiss = { editingIndex = -1 }
        )
    }

    if (showCheckoutDialog) {
        PurchaseCheckoutDialog(
            state = state,
            cashAccounts = cashAccounts,
            currencySymbol = currencySymbol,
            onRefChange = viewModel::setSupplierInvoiceRef,
            onDiscountChange = viewModel::setDiscount,
            onShippingChange = viewModel::setShippingCost,
            onPaymentTypeChange = viewModel::setPaymentType,
            onPaidAmountChange = viewModel::setPaidAmount,
            onCashAccountSelect = viewModel::selectCashAccount,
            onDueDateChange = viewModel::setDueDate,
            onNotesChange = viewModel::setNotes,
            onSubmit = { viewModel.submitPurchase(allowNegativeCash = false) },
            onDismiss = { showCheckoutDialog = false }
        )
    }
}

@Composable
private fun PurchaseCartRow(
    item: PurchaseCartItem,
    currencySymbol: String,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val lineTotal = QuantityUtils.lineTotal(item.unitPrice, item.quantity)
    Card(shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.product.name, fontWeight = FontWeight.Bold)
                Text(
                    text = "${MoneyUtils.format(item.unitPrice, currencySymbol)} × ${QuantityUtils.toDisplay(item.quantity, item.product.unit.title)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyUtils.format(lineTotal, currencySymbol),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = InfoBlue
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed) }
        }
    }
}

@Composable
private fun SupplierPickerDialog(
    suppliers: List<SupplierEntity>,
    onSelect: (SupplierEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(suppliers, query) {
        if (query.isBlank()) suppliers
        else suppliers.filter { it.name.contains(query, ignoreCase = true) || it.phone.contains(query) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر المورد", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                SearchBarField(query = query, onQueryChange = { query = it }, placeholder = "ابحث بالاسم أو الهاتف")
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(250.dp)) {
                    items(filtered, key = { it.id }) { supplier ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(supplier) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(supplier.name, fontWeight = FontWeight.SemiBold)
                            if (supplier.currentBalance > 0L) {
                                Text(
                                    text = "له: ${MoneyUtils.formatNumberOnly(supplier.currentBalance)}",
                                    color = LossRed,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun EditPurchaseItemDialog(
    item: PurchaseCartItem,
    currencySymbol: String,
    onConfirm: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyInput by remember { mutableStateOf(QuantityUtils.toDisplayNumberOnly(item.quantity)) }
    var priceInput by remember { mutableStateOf(item.unitPrice.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.product.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledNumberField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it },
                    label = "الكمية المشتراة",
                    suffix = item.product.unit.title,
                    allowDecimal = true
                )
                LabeledNumberField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = "سعر شراء الوحدة",
                    suffix = currencySymbol
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(QuantityUtils.parseFromInput(qtyInput), MoneyUtils.parseToLong(priceInput))
            }) { Text("تطبيق") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun PurchaseCheckoutDialog(
    state: com.mystore.manager.ui.viewmodel.PurchasesUiState,
    cashAccounts: List<com.mystore.manager.data.local.entity.CashAccountEntity>,
    currencySymbol: String,
    onRefChange: (String) -> Unit,
    onDiscountChange: (Long) -> Unit,
    onShippingChange: (Long) -> Unit,
    onPaymentTypeChange: (PaymentType) -> Unit,
    onPaidAmountChange: (Long) -> Unit,
    onCashAccountSelect: (Long) -> Unit,
    onDueDateChange: (Long?) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    var discountText by remember { mutableStateOf(if (state.discountAmount > 0L) state.discountAmount.toString() else "") }
    var shippingText by remember { mutableStateOf(if (state.shippingCost > 0L) state.shippingCost.toString() else "") }
    var paidText by remember { mutableStateOf(state.paidAmount.toString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تأكيد فاتورة الشراء", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(390.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = state.supplierInvoiceRef,
                        onValueChange = onRefChange,
                        label = { Text("رقم فاتورة المورد (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabeledNumberField(
                            value = discountText,
                            onValueChange = {
                                discountText = it
                                onDiscountChange(MoneyUtils.parseToLong(it))
                            },
                            label = "خصم مكتسب",
                            suffix = currencySymbol,
                            modifier = Modifier.weight(1f)
                        )
                        LabeledNumberField(
                            value = shippingText,
                            onValueChange = {
                                shippingText = it
                                onShippingChange(MoneyUtils.parseToLong(it))
                            },
                            label = "مصاريف نقل",
                            suffix = currencySymbol,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الإجمالي النهائي:", fontWeight = FontWeight.Bold)
                        Text(MoneyUtils.format(state.totalAmount, currencySymbol), fontWeight = FontWeight.Bold, color = InfoBlue)
                    }
                }
                item {
                    Text("طريقة الدفع", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentType.entries) { type ->
                            FilterChip(
                                selected = state.paymentType == type,
                                onClick = {
                                    onPaymentTypeChange(type)
                                    paidText = if (type == PaymentType.PARTIAL) "0" else state.totalAmount.toString()
                                },
                                label = { Text(type.title) }
                            )
                        }
                    }
                }
                if (state.paymentType == PaymentType.PARTIAL) {
                    item {
                        LabeledNumberField(
                            value = paidText,
                            onValueChange = {
                                paidText = it
                                onPaidAmountChange(MoneyUtils.parseToLong(it))
                            },
                            label = "المبلغ المدفوع للمورد",
                            suffix = currencySymbol
                        )
                    }
                }
                if (state.remainingAmount > 0L) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "المتبقي ديناً علينا: ${MoneyUtils.format(state.remainingAmount, currencySymbol)}",
                                color = DebtOrange,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { showDatePicker = true }) {
                                Text(state.dueDate?.let { DateUtils.formatDate(it) } ?: "تاريخ استحقاق")
                            }
                        }
                    }
                }
                if (state.effectivePaid > 0L) {
                    item {
                        Text("الدفع من حساب", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cashAccounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = state.cashAccountId == acc.id,
                                    onClick = { onCashAccountSelect(acc.id) },
                                    label = { Text("${acc.name} (${MoneyUtils.formatNumberOnly(acc.balance)})") }
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = onNotesChange,
                        label = { Text("ملاحظات (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onSubmit, enabled = !state.isSaving) {
                Text("حفظ الفاتورة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.dueDate ?: DateUtils.plusDays(DateUtils.now(), 7)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onDueDateChange(pickerState.selectedDateMillis)
                    showDatePicker = false
                }) { Text("اختيار") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") } }
        ) { DatePicker(state = pickerState) }
    }
}
