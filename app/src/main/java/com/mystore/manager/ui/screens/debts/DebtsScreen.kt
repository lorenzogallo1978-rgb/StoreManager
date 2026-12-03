package com.mystore.manager.ui.screens.debts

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.DebtsAndPaymentsViewModel

@Composable
fun DebtsScreen(
    currencySymbol: String = "ل.س",
    onOpenCustomerStatement: (Long) -> Unit,
    onOpenSupplierStatement: (Long) -> Unit,
    onSendDebtReminder: ((CustomerEntity) -> Unit)? = null,
    viewModel: DebtsAndPaymentsViewModel = hiltViewModel()
) {
    val debtors by viewModel.debtors.collectAsStateWithLifecycle()
    val creditors by viewModel.creditors.collectAsStateWithLifecycle()
    val totalCollect by viewModel.totalDebtsToCollect.collectAsStateWithLifecycle()
    val totalPay by viewModel.totalDebtsToPay.collectAsStateWithLifecycle()
    val overdueSales by viewModel.overdueSaleInvoices.collectAsStateWithLifecycle()
    val cashAccounts by viewModel.cashAccounts.collectAsStateWithLifecycle()
    val payments = viewModel.allPaymentsPaged.collectAsLazyPagingItems()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: ديون لي، 1: ديون علي، 2: سجل الدفعات
    var payingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var deletingPayment by remember { mutableStateOf<PaymentEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "الديون والدفعات") },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // شريط الإجماليات
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = DebtOrange.copy(alpha = 0.12f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("إجمالي ديون لي", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = MoneyUtils.format(totalCollect, currencySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DebtOrange
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = LossRed.copy(alpha = 0.12f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("إجمالي ديون علي", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = MoneyUtils.format(totalPay, currencySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LossRed
                        )
                    }
                }
            }

            if (overdueSales.isNotEmpty() && selectedTab == 0) {
                Surface(
                    color = LossRed.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = LossRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تنبيه: توجد ${overdueSales.size} فواتير بيع متأخرة عن موعد الاستحقاق",
                            color = LossRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("ديون لي (${debtors.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("ديون علي (${creditors.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("سجل الدفعات") })
            }

            when (selectedTab) {
                0 -> {
                    if (debtors.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.CheckCircle,
                            title = "لا توجد ديون على العملاء",
                            subtitle = "كل حسابات العملاء مسدّدة بالكامل"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(debtors, key = { it.id }) { customer ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenCustomerStatement(customer.id) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(customer.name, fontWeight = FontWeight.Bold)
                                            if (customer.phone.isNotBlank()) {
                                                Text(customer.phone, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                text = MoneyUtils.format(customer.currentBalance, currencySymbol),
                                                color = DebtOrange,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (customer.phone.isNotBlank() && onSendDebtReminder != null) {
                                            IconButton(onClick = { onSendDebtReminder(customer) }) {
                                                Icon(Icons.Filled.Share, contentDescription = "تذكير واتساب", tint = ProfitGreen)
                                            }
                                        }
                                        Button(onClick = { payingCustomer = customer }) {
                                            Icon(Icons.Filled.Payments, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("قبض")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (creditors.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.CheckCircle,
                            title = "لا توجد ديون للموردين",
                            subtitle = "ليس عليك أي مستحقات لموردين"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(creditors, key = { it.id }) { supplier ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSupplierStatement(supplier.id) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(supplier.name, fontWeight = FontWeight.Bold)
                                            if (supplier.phone.isNotBlank()) {
                                                Text(supplier.phone, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                text = MoneyUtils.format(supplier.currentBalance, currencySymbol),
                                                color = LossRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        OutlinedButton(onClick = { payingSupplier = supplier }) {
                                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("سداد")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (payments.itemCount == 0) {
                        EmptyStateView(
                            icon = Icons.Filled.Payments,
                            title = "سجل الدفعات فارغ",
                            subtitle = "ستظهر هنا كل الدفعات المقبوضة والمدفوعة"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(count = payments.itemCount) { index ->
                                val p = payments[index]
                                if (p != null) {
                                    val isCollect = p.partyType == PartyType.CUSTOMER
                                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${p.paymentNumber} · ${if (isCollect) "قبض من عميل" else "سداد لمورد"}",
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${DateUtils.formatDateTime(p.date)}${if (p.notes.isNotBlank()) " · ${p.notes}" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = MoneyUtils.format(p.amount, currencySymbol),
                                                    color = if (isCollect) ProfitGreen else LossRed,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            IconButton(onClick = { deletingPayment = p }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "إلغاء الدفعة", tint = LossRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    payingCustomer?.let { c ->
        RecordPaymentDialog(
            title = "قبض دفعة من: ${c.name}",
            maxAmount = c.currentBalance,
            currencySymbol = currencySymbol,
            cashAccounts = cashAccounts,
            onConfirm = { amount, accId, notes ->
                viewModel.collectFromCustomer(c.id, amount, accId, notes = notes) {
                    payingCustomer = null
                }
            },
            onDismiss = { payingCustomer = null }
        )
    }

    payingSupplier?.let { s ->
        RecordPaymentDialog(
            title = "سداد دفعة للمورد: ${s.name}",
            maxAmount = s.currentBalance,
            currencySymbol = currencySymbol,
            cashAccounts = cashAccounts,
            onConfirm = { amount, accId, notes ->
                viewModel.payToSupplier(s.id, amount, accId, notes = notes) {
                    payingSupplier = null
                }
            },
            onDismiss = { payingSupplier = null }
        )
    }

    deletingPayment?.let { p ->
        ConfirmActionDialog(
            title = "تأكيد إلغاء الدفعة",
            message = "هل تريد إلغاء الدفعة (${p.paymentNumber}) بقيمة ${MoneyUtils.format(p.amount, currencySymbol)}؟ سيتم إعادة الرصيد كما كان قبل الدفع.",
            confirmText = "نعم، إلغاء الدفعة",
            onConfirm = { viewModel.deletePayment(p.id) },
            onDismiss = { deletingPayment = null }
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    title: String,
    maxAmount: Long,
    currencySymbol: String,
    cashAccounts: List<CashAccountEntity>,
    onConfirm: (Long, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountInput by remember { mutableStateOf(maxAmount.toString()) }
    var selectedAccountId by remember {
        mutableLongStateOf(cashAccounts.firstOrNull { it.isDefault }?.id ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID)
    }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الدين الحالي: ${MoneyUtils.format(maxAmount, currencySymbol)}", fontWeight = FontWeight.SemiBold)
                LabeledNumberField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = "المبلغ المدفوع",
                    suffix = currencySymbol
                )
                Text("الحساب النقدي", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cashAccounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(MoneyUtils.parseToLong(amountInput), selectedAccountId, notes)
            }) { Text("تسجيل الدفعة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
