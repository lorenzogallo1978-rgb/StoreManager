package com.mystore.manager.ui.screens.cash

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.mystore.manager.data.local.entity.CashAccountType
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.ExpenseCategoryEntity
import com.mystore.manager.data.local.entity.ExpenseEntity
import com.mystore.manager.data.local.entity.IncomeEntity
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.CashAndExpensesViewModel

@Composable
fun CashAndExpensesScreen(
    currencySymbol: String = "ل.س",
    onBack: () -> Unit,
    viewModel: CashAndExpensesViewModel = hiltViewModel()
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val totalBalance by viewModel.totalBalance.collectAsStateWithLifecycle()
    val selectedAccountId by viewModel.selectedAccountId.collectAsStateWithLifecycle()
    val expenseCategories by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val selectedExpCatId by viewModel.selectedExpenseCategoryId.collectAsStateWithLifecycle()
    val dailySummary by viewModel.dailyCashSummary.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val transactions = viewModel.transactionsPaged.collectAsLazyPagingItems()
    val expenses = viewModel.expensesPaged.collectAsLazyPagingItems()
    val incomes = viewModel.incomesPaged.collectAsLazyPagingItems()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: الصندوق، 1: المصروفات، 2: المدخولات
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showCloseDayDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showAddExpCategoryDialog by remember { mutableStateOf(false) }
    var showAddIncomeDialog by remember { mutableStateOf(false) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deletingIncome by remember { mutableStateOf<IncomeEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "الصندوق والمصروفات", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showAddAccountDialog = true
                        1 -> showAddExpenseDialog = true
                        2 -> showAddIncomeDialog = true
                    }
                }
            ) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الصندوق") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("المصروفات") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("مدخولات أخرى") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("إجمالي الرصيد في جميع الحسابات", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = MoneyUtils.format(totalBalance, currencySymbol),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { showTransferDialog = true },
                                            enabled = accounts.size >= 2,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تحويل")
                                        }
                                        OutlinedButton(
                                            onClick = { showCloseDayDialog = true },
                                            enabled = accounts.isNotEmpty(),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.LockClock, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("إقفال يومي")
                                        }
                                    }
                                }
                            }
                        }

                        // بطاقات الحسابات
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedAccountId == null,
                                        onClick = { viewModel.selectAccount(null) },
                                        label = { Text("كل الحسابات") }
                                    )
                                }
                                items(accounts, key = { it.id }) { acc ->
                                    FilterChip(
                                        selected = selectedAccountId == acc.id,
                                        onClick = { viewModel.selectAccount(acc.id) },
                                        label = {
                                            Text("${acc.name}: ${MoneyUtils.formatNumberOnly(acc.balance)}")
                                        }
                                    )
                                }
                            }
                        }

                        // ملخص الحركة اليومية
                        item {
                            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("حركة الصندوق اليوم", fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("الافتتاحي:", style = MaterialTheme.typography.bodySmall)
                                        Text(MoneyUtils.format(dailySummary.openingBalance, currencySymbol), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("الداخل اليوم:", style = MaterialTheme.typography.bodySmall)
                                        Text("+ ${MoneyUtils.format(dailySummary.totalIn, currencySymbol)}", color = ProfitGreen, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("الخارج اليوم:", style = MaterialTheme.typography.bodySmall)
                                        Text("- ${MoneyUtils.format(dailySummary.totalOut, currencySymbol)}", color = LossRed, style = MaterialTheme.typography.bodySmall)
                                    }
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("المتوقع ختاماً:", fontWeight = FontWeight.Bold)
                                        Text(MoneyUtils.format(dailySummary.expectedClosing, currencySymbol), fontWeight = FontWeight.Bold, color = InfoBlue)
                                    }
                                }
                            }
                        }

                        item {
                            Text("سجل الحركات النقدية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }

                        items(count = transactions.itemCount) { index ->
                            val tx = transactions[index]
                            if (tx != null) {
                                val isIn = tx.type == CashTransactionType.IN || tx.type == CashTransactionType.TRANSFER_IN
                                Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tx.source.title} · ${tx.type.title}", fontWeight = FontWeight.SemiBold)
                                            if (tx.notes.isNotBlank()) {
                                                Text(tx.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(DateUtils.formatDateTime(tx.date), style = MaterialTheme.typography.labelSmall)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${if (isIn) "+" else "-"}${MoneyUtils.formatNumberOnly(tx.amount)}",
                                                color = if (isIn) ProfitGreen else LossRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "الرصيد: ${MoneyUtils.formatNumberOnly(tx.balanceAfter)}",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedExpCatId == null,
                                        onClick = { viewModel.selectExpenseCategory(null) },
                                        label = { Text("الكل") }
                                    )
                                }
                                items(expenseCategories, key = { it.id }) { cat ->
                                    FilterChip(
                                        selected = selectedExpCatId == cat.id,
                                        onClick = {
                                            viewModel.selectExpenseCategory(if (selectedExpCatId == cat.id) null else cat.id)
                                        },
                                        label = { Text(cat.name) }
                                    )
                                }
                            }
                            TextButton(onClick = { showAddExpCategoryDialog = true }) {
                                Text("+ تصنيف")
                            }
                        }

                        if (expenses.itemCount == 0) {
                            EmptyStateView(
                                icon = Icons.Filled.AccountBalanceWallet,
                                title = "لا توجد مصروفات مسجلة",
                                actionLabel = "تسجيل مصروف",
                                onAction = { showAddExpenseDialog = true }
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(count = expenses.itemCount) { index ->
                                    val e = expenses[index]
                                    if (e != null) {
                                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(e.title.ifBlank { "مصروف" }, fontWeight = FontWeight.Bold)
                                                    if (e.notes.isNotBlank()) {
                                                        Text(e.notes, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    Text(DateUtils.formatDateTime(e.date), style = MaterialTheme.typography.labelSmall)
                                                }
                                                Text(
                                                    MoneyUtils.format(e.amount, currencySymbol),
                                                    color = LossRed,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                IconButton(onClick = { deletingExpense = e }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (incomes.itemCount == 0) {
                        EmptyStateView(
                            icon = Icons.Filled.AccountBalanceWallet,
                            title = "لا توجد مدخولات إضافية",
                            subtitle = "سجّل هنا أي دخل للمحل خارج فواتير البيع",
                            actionLabel = "إضافة دخل",
                            onAction = { showAddIncomeDialog = true }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(count = incomes.itemCount) { index ->
                                val inc = incomes[index]
                                if (inc != null) {
                                    Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(inc.title, fontWeight = FontWeight.Bold)
                                                if (inc.notes.isNotBlank()) {
                                                    Text(inc.notes, style = MaterialTheme.typography.bodySmall)
                                                }
                                                Text(DateUtils.formatDateTime(inc.date), style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text(
                                                MoneyUtils.format(inc.amount, currencySymbol),
                                                color = ProfitGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(onClick = { deletingIncome = inc }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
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

    if (showAddAccountDialog) {
        AddCashAccountDialog(
            currencySymbol = currencySymbol,
            onSave = {
                viewModel.saveAccount(it)
                showAddAccountDialog = false
            },
            onDismiss = { showAddAccountDialog = false }
        )
    }

    if (showTransferDialog && accounts.size >= 2) {
        TransferCashDialog(
            accounts = accounts,
            currencySymbol = currencySymbol,
            onConfirm = { fromId, toId, amt, notes ->
                viewModel.transferBetweenAccounts(fromId, toId, amt, notes)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false }
        )
    }

    if (showCloseDayDialog && accounts.isNotEmpty()) {
        CloseDayDialog(
            accounts = accounts,
            currencySymbol = currencySymbol,
            onConfirm = { accId, actual, notes ->
                viewModel.closeDayWithActualBalance(accId, actual, notes)
                showCloseDayDialog = false
            },
            onDismiss = { showCloseDayDialog = false }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            categories = expenseCategories,
            accounts = accounts,
            currencySymbol = currencySymbol,
            onConfirm = { catId, title, amt, accId, notes ->
                viewModel.recordExpense(catId, title, amt, accId, notes = notes)
                showAddExpenseDialog = false
            },
            onDismiss = { showAddExpenseDialog = false }
        )
    }

    if (showAddExpCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExpCategoryDialog = false },
            title = { Text("تصنيف مصروفات جديد", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("اسم التصنيف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveExpenseCategory(ExpenseCategoryEntity(name = catName))
                    showAddExpCategoryDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddExpCategoryDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showAddIncomeDialog) {
        AddIncomeDialog(
            accounts = accounts,
            currencySymbol = currencySymbol,
            onConfirm = { title, amt, accId, notes ->
                viewModel.recordIncome(title, amt, accId, notes = notes)
                showAddIncomeDialog = false
            },
            onDismiss = { showAddIncomeDialog = false }
        )
    }

    deletingExpense?.let { exp ->
        ConfirmActionDialog(
            title = "إلغاء مصروف",
            message = "هل تريد إلغاء المصروف (${exp.title}) بقيمة ${MoneyUtils.format(exp.amount, currencySymbol)} وإعادة المبلغ للصندوق؟",
            confirmText = "نعم، إلغاء",
            onConfirm = { viewModel.deleteExpense(exp.id) },
            onDismiss = { deletingExpense = null }
        )
    }

    deletingIncome?.let { inc ->
        ConfirmActionDialog(
            title = "إلغاء دخل إضافي",
            message = "هل تريد إلغاء (${inc.title}) بقيمة ${MoneyUtils.format(inc.amount, currencySymbol)}؟",
            confirmText = "نعم، إلغاء",
            onConfirm = { viewModel.deleteIncome(inc.id) },
            onDismiss = { deletingIncome = null }
        )
    }
}

@Composable
private fun AddCashAccountDialog(
    currencySymbol: String,
    onSave: (CashAccountEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CashAccountType.CASH) }
    var balanceText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة حساب / صندوق", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الحساب (بنك، محفظة، درج...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CashAccountType.entries) { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.title) })
                    }
                }
                LabeledNumberField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = "الرصيد الافتتاحي",
                    suffix = currencySymbol
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(CashAccountEntity(name = name, type = type, balance = MoneyUtils.parseToLong(balanceText)))
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun TransferCashDialog(
    accounts: List<CashAccountEntity>,
    currencySymbol: String,
    onConfirm: (Long, Long, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var fromId by remember { mutableLongStateOf(accounts.first().id) }
    var toId by remember { mutableLongStateOf(accounts.last().id) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحويل بين الحسابات", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("من حساب:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(selected = fromId == acc.id, onClick = { fromId = acc.id }, label = { Text(acc.name) })
                    }
                }
                Text("إلى حساب:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(selected = toId == acc.id, onClick = { toId = acc.id }, label = { Text(acc.name) })
                    }
                }
                LabeledNumberField(value = amountText, onValueChange = { amountText = it }, label = "المبلغ", suffix = currencySymbol)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(fromId, toId, MoneyUtils.parseToLong(amountText), notes) }) { Text("تحويل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CloseDayDialog(
    accounts: List<CashAccountEntity>,
    currencySymbol: String,
    onConfirm: (Long, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedAcc by remember { mutableStateOf(accounts.first()) }
    var actualText by remember { mutableStateOf(selectedAcc.balance.toString()) }
    var notes by remember { mutableStateOf("") }
    val actualVal = MoneyUtils.parseToLong(actualText)
    val diff = actualVal - selectedAcc.balance

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إقفال يومي ومطابقة الصندوق", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedAcc.id == acc.id,
                            onClick = {
                                selectedAcc = acc
                                actualText = acc.balance.toString()
                            },
                            label = { Text(acc.name) }
                        )
                    }
                }
                Text("الرصيد الدفتري: ${MoneyUtils.format(selectedAcc.balance, currencySymbol)}")
                LabeledNumberField(value = actualText, onValueChange = { actualText = it }, label = "الرصيد الفعلي بالعدّ", suffix = currencySymbol)
                Text(
                    text = "الفرق: ${if (diff >= 0) "+" else ""}${MoneyUtils.format(diff, currencySymbol)}",
                    color = when {
                        diff == 0L -> ProfitGreen
                        diff > 0L -> InfoBlue
                        else -> DebtOrange
                    },
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظة الإقفال") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedAcc.id, actualVal, notes) }) { Text("اعتماد الإقفال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddExpenseDialog(
    categories: List<ExpenseCategoryEntity>,
    accounts: List<CashAccountEntity>,
    currencySymbol: String,
    onConfirm: (Long, String, Long, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var catId by remember { mutableLongStateOf(categories.firstOrNull()?.id ?: 1L) }
    var accId by remember { mutableLongStateOf(accounts.firstOrNull { it.isDefault }?.id ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل مصروف", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("التصنيف:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { c ->
                        FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.name) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("البيان (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LabeledNumberField(value = amountText, onValueChange = { amountText = it }, label = "المبلغ *", suffix = currencySymbol)
                Text("من حساب:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { a ->
                        FilterChip(selected = accId == a.id, onClick = { accId = a.id }, label = { Text(a.name) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(catId, title, MoneyUtils.parseToLong(amountText), accId, notes) }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddIncomeDialog(
    accounts: List<CashAccountEntity>,
    currencySymbol: String,
    onConfirm: (String, Long, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    var accId by remember { mutableLongStateOf(accounts.firstOrNull { it.isDefault }?.id ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل دخل إضافي", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("مصدر الدخل *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LabeledNumberField(value = amountText, onValueChange = { amountText = it }, label = "المبلغ *", suffix = currencySymbol)
                Text("إلى حساب:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts, key = { it.id }) { a ->
                        FilterChip(selected = accId == a.id, onClick = { accId = a.id }, label = { Text(a.name) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, MoneyUtils.parseToLong(amountText), accId, notes) }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
