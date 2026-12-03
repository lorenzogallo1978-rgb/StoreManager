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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.domain.model.SaleCartItem
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.SearchBarField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.SalesViewModel

@Composable
fun PosSaleScreen(
    currencySymbol: String = "ل.س",
    scannedBarcode: String? = null,
    onConsumeScannedBarcode: () -> Unit = {},
    onOpenScanner: () -> Unit,
    onInvoiceSaved: (Long) -> Unit,
    viewModel: SalesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val cashAccounts by viewModel.cashAccounts.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableIntStateOf(-1) }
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
        topBar = {
            StoreTopBar(
                title = "فاتورة بيع سريعة",
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("جملة", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = state.isWholesaleMode,
                            onCheckedChange = viewModel::toggleWholesaleMode
                        )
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
        ) {
            // اختيار العميل
            Surface(
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCustomerPicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("العميل", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = state.selectedCustomer?.name ?: "زبون نقدي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "تغيير",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // البحث وإضافة الأصناف
            SearchBarField(
                query = searchQuery,
                onQueryChange = { q ->
                    searchQuery = q
                    viewModel.searchProducts(q)
                },
                placeholder = "أضف صنفاً بالاسم أو الباركود...",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                trailingExtra = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "مسح الباركود")
                    }
                }
            )

            // نتائج البحث المنسدلة
            if (searchQuery.isNotBlank() && state.searchResults.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(180.dp),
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
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "متاح: ${QuantityUtils.toDisplay(prod.stockQuantity, prod.unit.title)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = MoneyUtils.format(
                                        if (state.isWholesaleMode && prod.wholesalePrice > 0L) prod.wholesalePrice else prod.sellPrice,
                                        currencySymbol
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = ProfitGreen
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            // السلة
            if (state.items.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.PointOfSale,
                    title = "السلة فارغة",
                    subtitle = "ابحث عن منتج بالأعلى أو امسح الباركود لإضافته إلى الفاتورة",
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
                        SaleCartRow(
                            item = item,
                            currencySymbol = currencySymbol,
                            onIncrement = {
                                viewModel.updateItem(
                                    idx,
                                    item.quantity + QuantityUtils.SCALE,
                                    item.unitPrice,
                                    item.discountAmount
                                )
                            },
                            onDecrement = {
                                viewModel.updateItem(
                                    idx,
                                    item.quantity - QuantityUtils.SCALE,
                                    item.unitPrice,
                                    item.discountAmount
                                )
                            },
                            onEdit = { editingItemIndex = idx },
                            onRemove = { viewModel.removeItem(idx) }
                        )
                    }
                }
            }

            // شريط الإجمالي وزر إتمام البيع
            Surface(tonalElevation = 4.dp, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("الإجمالي النهائي", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = MoneyUtils.format(state.totalAmount, currencySymbol),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = { showCheckoutDialog = true },
                        enabled = state.items.isNotEmpty() && !state.isSaving,
                        modifier = Modifier.height(50.dp)
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp))
                        } else {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إتمام البيع", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = customers,
            onSelect = {
                viewModel.selectCustomer(it)
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (editingItemIndex in state.items.indices) {
        val item = state.items[editingItemIndex]
        EditSaleItemDialog(
            item = item,
            currencySymbol = currencySymbol,
            onConfirm = { qty, price, disc ->
                viewModel.updateItem(editingItemIndex, qty, price, disc)
                editingItemIndex = -1
            },
            onDismiss = { editingItemIndex = -1 }
        )
    }

    if (showCheckoutDialog) {
        SaleCheckoutDialog(
            state = state,
            cashAccounts = cashAccounts,
            currencySymbol = currencySymbol,
            onDiscountChange = viewModel::setDiscount,
            onTaxToggle = viewModel::setTaxEnabled,
            onPaymentTypeChange = viewModel::setPaymentType,
            onPaidAmountChange = viewModel::setPaidAmount,
            onCashAccountSelect = viewModel::selectCashAccount,
            onDueDateChange = viewModel::setDueDate,
            onNotesChange = viewModel::setNotes,
            onSubmit = { viewModel.submitSale(false) },
            onDismiss = { showCheckoutDialog = false }
        )
    }

    state.creditLimitWarning?.let { warningMsg ->
        ConfirmActionDialog(
            title = "تجاوز الحد الائتماني",
            message = "$warningMsg\n\nهل تريد السماح بالبيع رغم تجاوز الحد؟",
            confirmText = "نعم، حفظ الفاتورة",
            isDestructive = false,
            onConfirm = { viewModel.submitSale(ignoreCreditLimit = true) },
            onDismiss = { viewModel.clearError() }
        )
    }
}

@Composable
private fun SaleCartRow(
    item: SaleCartItem,
    currencySymbol: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val lineTotal = (QuantityUtils.lineTotal(item.unitPrice, item.quantity) - item.discountAmount).coerceAtLeast(0L)
    Card(shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.product.name, fontWeight = FontWeight.Bold)
                Text(
                    text = "${MoneyUtils.format(item.unitPrice, currencySymbol)} × ${QuantityUtils.toDisplay(item.quantity, item.product.unit.title)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.discountAmount > 0L) {
                    Text(
                        text = "خصم: ${MoneyUtils.format(item.discountAmount, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DebtOrange
                    )
                }
                Text(
                    text = MoneyUtils.format(lineTotal, currencySymbol),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = ProfitGreen
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDecrement) { Icon(Icons.Filled.Remove, contentDescription = "إنقاص") }
                IconButton(onClick = onIncrement) { Icon(Icons.Filled.Add, contentDescription = "زيادة") }
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "تعديل") }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed) }
            }
        }
    }
}

@Composable
private fun CustomerPickerDialog(
    customers: List<CustomerEntity>,
    onSelect: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        if (query.isBlank()) customers
        else customers.filter { it.name.contains(query, ignoreCase = true) || it.phone.contains(query) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر العميل", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                SearchBarField(query = query, onQueryChange = { query = it }, placeholder = "ابحث بالاسم أو الهاتف")
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(filtered, key = { it.id }) { customer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(customer) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(customer.name, fontWeight = FontWeight.SemiBold)
                                if (customer.phone.isNotBlank()) {
                                    Text(customer.phone, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (customer.currentBalance > 0L) {
                                Text(
                                    text = "دين: ${MoneyUtils.formatNumberOnly(customer.currentBalance)}",
                                    color = DebtOrange,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun EditSaleItemDialog(
    item: SaleCartItem,
    currencySymbol: String,
    onConfirm: (Long, Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyInput by remember { mutableStateOf(QuantityUtils.toDisplayNumberOnly(item.quantity)) }
    var priceInput by remember { mutableStateOf(item.unitPrice.toString()) }
    var discountInput by remember { mutableStateOf(if (item.discountAmount > 0L) item.discountAmount.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.product.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledNumberField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it },
                    label = "الكمية (المتاح: ${QuantityUtils.toDisplayNumberOnly(item.product.stockQuantity)})",
                    suffix = item.product.unit.title,
                    allowDecimal = true
                )
                LabeledNumberField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = "سعر الوحدة",
                    suffix = currencySymbol
                )
                LabeledNumberField(
                    value = discountInput,
                    onValueChange = { discountInput = it },
                    label = "خصم على الصنف",
                    suffix = currencySymbol
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(
                    QuantityUtils.parseFromInput(qtyInput),
                    MoneyUtils.parseToLong(priceInput),
                    MoneyUtils.parseToLong(discountInput)
                )
            }) { Text("تطبيق") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun SaleCheckoutDialog(
    state: com.mystore.manager.ui.viewmodel.SalesUiState,
    cashAccounts: List<com.mystore.manager.data.local.entity.CashAccountEntity>,
    currencySymbol: String,
    onDiscountChange: (Boolean, Double) -> Unit,
    onTaxToggle: (Boolean) -> Unit,
    onPaymentTypeChange: (PaymentType) -> Unit,
    onPaidAmountChange: (Long) -> Unit,
    onCashAccountSelect: (Long) -> Unit,
    onDueDateChange: (Long?) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    var discountText by remember {
        mutableStateOf(
            if (state.isDiscountPercentage && state.discountPercentage > 0) state.discountPercentage.toString()
            else if (!state.isDiscountPercentage && state.discountValueInput > 0) state.discountValueInput.toString()
            else ""
        )
    }
    var paidText by remember { mutableStateOf(state.paidAmount.toString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إتمام وتأكيد الفاتورة", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("المجموع الفرعي:")
                        Text(MoneyUtils.format(state.subtotal, currencySymbol), fontWeight = FontWeight.SemiBold)
                    }
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LabeledNumberField(
                            value = discountText,
                            onValueChange = {
                                discountText = it
                                val num = it.toDoubleOrNull() ?: 0.0
                                onDiscountChange(state.isDiscountPercentage, num)
                            },
                            label = if (state.isDiscountPercentage) "خصم (%)" else "خصم (مبلغ)",
                            allowDecimal = state.isDiscountPercentage,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = state.isDiscountPercentage,
                            onClick = {
                                val nextIsPct = !state.isDiscountPercentage
                                val num = discountText.toDoubleOrNull() ?: 0.0
                                onDiscountChange(nextIsPct, num)
                            },
                            label = { Text(if (state.isDiscountPercentage) "%" else currencySymbol) }
                        )
                    }
                }
                if (state.taxRate > 0.0) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ضريبة (${state.taxRate}%): ${MoneyUtils.format(state.taxAmount, currencySymbol)}")
                            Switch(checked = state.applyTax, onCheckedChange = onTaxToggle)
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الإجمالي النهائي:", fontWeight = FontWeight.Bold)
                        Text(
                            MoneyUtils.format(state.totalAmount, currencySymbol),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                            label = "المبلغ المدفوع الآن",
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
                                "المتبقي ديناً: ${MoneyUtils.format(state.remainingAmount, currencySymbol)}",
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
                        Text("الحساب المستلم", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cashAccounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = state.cashAccountId == acc.id,
                                    onClick = { onCashAccountSelect(acc.id) },
                                    label = { Text(acc.name) }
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
                Text("تأكيد وحفظ")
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
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
