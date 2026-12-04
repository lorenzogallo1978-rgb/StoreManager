package com.mystore.manager.ui.screens.reports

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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.ui.components.LabeledProgressRow
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.theme.Teal700
import com.mystore.manager.ui.viewmodel.ReportExportViewModel
import com.mystore.manager.ui.viewmodel.ReportPeriod
import com.mystore.manager.ui.viewmodel.ReportsViewModel

@Composable
fun ReportsScreen(
    currencySymbol: String = "ل.س",
    onBack: () -> Unit,
    reportsViewModel: ReportsViewModel = hiltViewModel(),
    exportViewModel: ReportExportViewModel = hiltViewModel()
) {
    val selectedPeriod by reportsViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val dateRange by reportsViewModel.dateRange.collectAsStateWithLifecycle()
    val pnl by reportsViewModel.profitAndLoss.collectAsStateWithLifecycle()
    val balanceSheet by reportsViewModel.balanceSheet.collectAsStateWithLifecycle()
    val topProducts by reportsViewModel.topProducts.collectAsStateWithLifecycle()
    val leastProducts by reportsViewModel.leastProducts.collectAsStateWithLifecycle()
    val productProfits by reportsViewModel.productProfits.collectAsStateWithLifecycle()
    val categorySales by reportsViewModel.categorySales.collectAsStateWithLifecycle()
    val topCustomers by reportsViewModel.topCustomers.collectAsStateWithLifecycle()
    val expensesByCategory by reportsViewModel.expensesByCategory.collectAsStateWithLifecycle()
    val dailySales by reportsViewModel.dailySales.collectAsStateWithLifecycle()
    val dailyProfit by reportsViewModel.dailyProfit.collectAsStateWithLifecycle()

    val allProducts by exportViewModel.allProducts.collectAsStateWithLifecycle()
    val lowStock by exportViewModel.lowStockProducts.collectAsStateWithLifecycle()
    val invCost by exportViewModel.inventoryCostTotal.collectAsStateWithLifecycle()
    val invSell by exportViewModel.inventorySellTotal.collectAsStateWithLifecycle()
    val debtors by exportViewModel.debtors.collectAsStateWithLifecycle()
    val creditors by exportViewModel.creditors.collectAsStateWithLifecycle()
    val overdueSales by exportViewModel.overdueSales.collectAsStateWithLifecycle()
    val overduePurchases by exportViewModel.overduePurchases.collectAsStateWithLifecycle()
    val salesInRange by exportViewModel.salesInRange.collectAsStateWithLifecycle()
    val purchasesInRange by exportViewModel.purchasesInRange.collectAsStateWithLifecycle()
    val cashTransactions by exportViewModel.dailyCashTransactions.collectAsStateWithLifecycle()
    val dailyCashIn by exportViewModel.dailyCashIn.collectAsStateWithLifecycle()
    val dailyCashOut by exportViewModel.dailyCashOut.collectAsStateWithLifecycle()
    val isExporting by exportViewModel.isExporting.collectAsStateWithLifecycle()
    val exportMessage by exportViewModel.message.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var tempStartDate by remember { mutableLongStateOf(dateRange.start) }
    var cashDay by remember { mutableLongStateOf(DateUtils.now()) }
    var showCashDayPicker by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(dateRange) {
        exportViewModel.syncDateRange(dateRange.start, dateRange.end)
    }

    LaunchedEffect(exportMessage) {
        exportMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            exportViewModel.clearMessage()
        }
    }

    val tabs = listOf(
        "الأرباح والخسائر",
        "المبيعات والمشتريات",
        "المخزون",
        "الديون والمتأخرات",
        "المصروفات والصندوق",
        "الميزانية"
    )

    Scaffold(
        topBar = { StoreTopBar(title = "التقارير والتحليلات", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isExporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // شريط الفترات الزمنية (يظهر للتقارير المرتبطة بفترة)
            if (selectedTab in listOf(0, 1, 4)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ReportPeriod.entries) { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = {
                                if (period == ReportPeriod.CUSTOM) {
                                    showStartPicker = true
                                } else {
                                    reportsViewModel.selectPeriod(period)
                                }
                            },
                            label = { Text(period.title) }
                        )
                    }
                }
                Text(
                    text = "الفترة: ${DateUtils.formatDate(dateRange.start)} — ${DateUtils.formatDate(dateRange.end)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            when (selectedTab) {
                // 0) الأرباح والخسائر
                0 -> ProfitAndLossTab(
                    pnl = pnl,
                    dailySales = dailySales,
                    dailyProfit = dailyProfit,
                    topProducts = topProducts,
                    leastProducts = leastProducts,
                    productProfits = productProfits,
                    categorySales = categorySales,
                    topCustomers = topCustomers,
                    currencySymbol = currencySymbol,
                    onExportPdf = { exportViewModel.exportProfitAndLoss(asPdf = true, pnl = pnl, cur = currencySymbol) },
                    onExportCsv = { exportViewModel.exportProfitAndLoss(asPdf = false, pnl = pnl, cur = currencySymbol) }
                )

                // 1) المبيعات والمشتريات
                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ExportActionButtons(
                            onPdf = { exportViewModel.exportSalesAndPurchases(asPdf = true, cur = currencySymbol) },
                            onCsv = { exportViewModel.exportSalesAndPurchases(asPdf = false, cur = currencySymbol) }
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatCard(
                                title = "المبيعات (${salesInRange.size})",
                                value = MoneyUtils.format(salesInRange.sumOf { it.totalAmount }, currencySymbol),
                                color = Teal700,
                                modifier = Modifier.weight(1f)
                            )
                            MiniStatCard(
                                title = "المشتريات (${purchasesInRange.size})",
                                value = MoneyUtils.format(purchasesInRange.sumOf { it.totalAmount }, currencySymbol),
                                color = InfoBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item { Text("فواتير البيع (${salesInRange.size})", fontWeight = FontWeight.Bold) }
                    items(salesInRange, key = { "s_${it.id}" }) { inv ->
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(inv.invoiceNumber, fontWeight = FontWeight.Bold, color = Teal700)
                                    Text(DateUtils.formatDateTime(inv.date), style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(MoneyUtils.format(inv.totalAmount, currencySymbol), fontWeight = FontWeight.Bold)
                                    if (inv.remainingAmount > 0L) {
                                        Text("متبقي: ${MoneyUtils.formatNumberOnly(inv.remainingAmount)}", color = DebtOrange, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    item { Text("فواتير الشراء (${purchasesInRange.size})", fontWeight = FontWeight.Bold) }
                    items(purchasesInRange, key = { "p_${it.id}" }) { inv ->
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(inv.invoiceNumber, fontWeight = FontWeight.Bold, color = InfoBlue)
                                    Text(DateUtils.formatDateTime(inv.date), style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(MoneyUtils.format(inv.totalAmount, currencySymbol), fontWeight = FontWeight.Bold)
                                    if (inv.remainingAmount > 0L) {
                                        Text("متبقي: ${MoneyUtils.formatNumberOnly(inv.remainingAmount)}", color = LossRed, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2) المخزون والنواقص وقيمته
                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ExportActionButtons(
                            onPdf = { exportViewModel.exportInventory(asPdf = true, cur = currencySymbol) },
                            onCsv = { exportViewModel.exportInventory(asPdf = false, cur = currencySymbol) }
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatCard("قيمة المخزون (تكلفة)", MoneyUtils.format(invCost, currencySymbol), Teal700, Modifier.weight(1f))
                            MiniStatCard("قيمة المخزون (بيع)", MoneyUtils.format(invSell, currencySymbol), ProfitGreen, Modifier.weight(1f))
                        }
                    }
                    if (lowStock.isNotEmpty()) {
                        item { Text("النواقص (${lowStock.size})", fontWeight = FontWeight.Bold, color = DebtOrange) }
                        items(lowStock, key = { "low_${it.id}" }) { p ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = DebtOrange.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(p.name, fontWeight = FontWeight.Bold)
                                    Text(QuantityUtils.toDisplay(p.stockQuantity, p.unit.title), color = LossRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item { Text("جرد جميع الأصناف (${allProducts.size})", fontWeight = FontWeight.Bold) }
                    items(allProducts, key = { "inv_${it.id}" }) { p ->
                        val valCost = (p.stockQuantity * p.buyPrice) / QuantityUtils.SCALE
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "الكمية: ${QuantityUtils.toDisplay(p.stockQuantity, p.unit.title)} · شراء: ${MoneyUtils.formatNumberOnly(p.buyPrice)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(MoneyUtils.format(valCost, currencySymbol), fontWeight = FontWeight.Bold, color = Teal700)
                            }
                        }
                    }
                }

                // 3) الديون والمتأخرات
                3 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ExportActionButtons(
                            onPdf = { exportViewModel.exportDebts(asPdf = true, cur = currencySymbol) },
                            onCsv = { exportViewModel.exportDebts(asPdf = false, cur = currencySymbol) }
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatCard("إجمالي ديون لي", MoneyUtils.format(debtors.sumOf { it.currentBalance }, currencySymbol), DebtOrange, Modifier.weight(1f))
                            MiniStatCard("إجمالي ديون علي", MoneyUtils.format(creditors.sumOf { it.currentBalance }, currencySymbol), LossRed, Modifier.weight(1f))
                        }
                    }
                    if (overdueSales.isNotEmpty() || overduePurchases.isNotEmpty()) {
                        item {
                            Text(
                                "الفواتير المتأخرة (${overdueSales.size + overduePurchases.size})",
                                fontWeight = FontWeight.Bold,
                                color = LossRed
                            )
                        }
                        items(overdueSales, key = { "ov_s_${it.id}" }) { inv ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = LossRed.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("بيع متأخرة: ${inv.invoiceNumber}", fontWeight = FontWeight.Bold, color = LossRed)
                                        inv.dueDate?.let { Text("الاستحقاق: ${DateUtils.formatDate(it)}", style = MaterialTheme.typography.labelSmall) }
                                    }
                                    Text(MoneyUtils.format(inv.remainingAmount, currencySymbol), fontWeight = FontWeight.Bold, color = LossRed)
                                }
                            }
                        }
                        items(overduePurchases, key = { "ov_p_${it.id}" }) { inv ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = LossRed.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("شراء متأخرة: ${inv.invoiceNumber}", fontWeight = FontWeight.Bold, color = LossRed)
                                        inv.dueDate?.let { Text("الاستحقاق: ${DateUtils.formatDate(it)}", style = MaterialTheme.typography.labelSmall) }
                                    }
                                    Text(MoneyUtils.format(inv.remainingAmount, currencySymbol), fontWeight = FontWeight.Bold, color = LossRed)
                                }
                            }
                        }
                    }
                    item { Text("العملاء المدينون (${debtors.size})", fontWeight = FontWeight.Bold) }
                    items(debtors, key = { "d_${it.id}" }) { c ->
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(c.name, fontWeight = FontWeight.SemiBold)
                                Text(MoneyUtils.format(c.currentBalance, currencySymbol), color = DebtOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item { Text("الموردون الدائنون (${creditors.size})", fontWeight = FontWeight.Bold) }
                    items(creditors, key = { "c_${it.id}" }) { s ->
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.name, fontWeight = FontWeight.SemiBold)
                                Text(MoneyUtils.format(s.currentBalance, currencySymbol), color = LossRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 4) المصروفات حسب التصنيف + الحركة اليومية للصندوق
                4 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        val expHeaders = listOf("التصنيف", "المبلغ ($currencySymbol)")
                        val expRows = expensesByCategory.map { listOf(it.categoryName, MoneyUtils.formatNumberOnly(it.totalAmount)) }
                        ExportActionButtons(
                            onPdf = {
                                exportViewModel.exportReport(
                                    asPdf = true,
                                    filePrefix = "expenses_report",
                                    title = "تقرير المصروفات وحركة الصندوق",
                                    subtitle = "المصروفات من ${DateUtils.formatDate(dateRange.start)} إلى ${DateUtils.formatDate(dateRange.end)}",
                                    summaryRows = listOf(
                                        "إجمالي المصروفات" to MoneyUtils.format(expensesByCategory.sumOf { it.totalAmount }, currencySymbol),
                                        "داخل الصندوق (${DateUtils.formatDate(cashDay)})" to MoneyUtils.format(dailyCashIn, currencySymbol),
                                        "خارج الصندوق (${DateUtils.formatDate(cashDay)})" to MoneyUtils.format(dailyCashOut, currencySymbol)
                                    ),
                                    headers = expHeaders,
                                    rows = expRows
                                )
                            },
                            onCsv = {
                                exportViewModel.exportReport(
                                    asPdf = false,
                                    filePrefix = "expenses_report",
                                    title = "تقرير المصروفات",
                                    subtitle = "",
                                    summaryRows = emptyList(),
                                    headers = expHeaders,
                                    rows = expRows
                                )
                            }
                        )
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("المصروفات حسب التصنيف", fontWeight = FontWeight.Bold)
                                if (expensesByCategory.isEmpty()) {
                                    Text("لا توجد مصروفات في هذه الفترة", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    val maxExp = expensesByCategory.maxOf { it.totalAmount.coerceAtLeast(1L) }
                                    expensesByCategory.forEach { cat ->
                                        LabeledProgressRow(
                                            label = cat.categoryName,
                                            amount = cat.totalAmount,
                                            maxAmount = maxExp,
                                            currencySymbol = currencySymbol,
                                            color = LossRed
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("حركة الصندوق اليومية", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showCashDayPicker = true }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(DateUtils.formatDate(cashDay))
                            }
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniStatCard("إجمالي الداخل", MoneyUtils.format(dailyCashIn, currencySymbol), ProfitGreen, Modifier.weight(1f))
                            MiniStatCard("إجمالي الخارج", MoneyUtils.format(dailyCashOut, currencySymbol), LossRed, Modifier.weight(1f))
                        }
                    }

                    items(cashTransactions, key = { it.id }) { tx ->
                        val isIn = tx.type == CashTransactionType.IN || tx.type == CashTransactionType.TRANSFER_IN
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tx.source.title} · ${tx.type.title}", fontWeight = FontWeight.SemiBold)
                                    if (tx.notes.isNotBlank()) Text(tx.notes, style = MaterialTheme.typography.labelSmall)
                                    Text(DateUtils.formatTimeOnly(tx.date), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = "${if (isIn) "+" else "-"}${MoneyUtils.formatNumberOnly(tx.amount)}",
                                    color = if (isIn) ProfitGreen else LossRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 5) الميزانية المبسطة للمحل
                5 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ExportActionButtons(
                            onPdf = { exportViewModel.exportBalanceSheet(asPdf = true, sheet = balanceSheet, cur = currencySymbol) },
                            onCsv = { exportViewModel.exportBalanceSheet(asPdf = false, sheet = balanceSheet, cur = currencySymbol) }
                        )
                    }
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("الأصول (موجودات المحل)", fontWeight = FontWeight.Bold, color = Teal700)
                                SheetRow("النقدية في الصناديق والبنوك", MoneyUtils.format(balanceSheet.cashTotal, currencySymbol), InfoBlue)
                                SheetRow("قيمة المخزون (بسعر التكلفة)", MoneyUtils.format(balanceSheet.inventoryCostValue, currencySymbol), Teal700)
                                SheetRow("ديون لي عند العملاء", MoneyUtils.format(balanceSheet.receivables, currencySymbol), DebtOrange)
                                HorizontalDivider()
                                SheetRow("إجمالي الأصول", MoneyUtils.format(balanceSheet.totalAssets, currencySymbol), Teal700, bold = true)
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("الخصوم وصافي رأس المال", fontWeight = FontWeight.Bold, color = LossRed)
                                SheetRow("ديون علي للموردين", MoneyUtils.format(balanceSheet.payables, currencySymbol), LossRed)
                                HorizontalDivider()
                                SheetRow(
                                    "صافي رأس المال التقديري (الأصول - الخصوم)",
                                    MoneyUtils.format(balanceSheet.netWorth, currencySymbol),
                                    if (balanceSheet.netWorth >= 0L) ProfitGreen else LossRed,
                                    bold = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateRange.start)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    tempStartDate = state.selectedDateMillis ?: dateRange.start
                    showStartPicker = false
                    showEndPicker = true
                }) { Text("التالي (تاريخ النهاية)") }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state, title = { Text("من تاريخ", modifier = Modifier.padding(16.dp)) }) }
    }

    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateRange.end)
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val end = state.selectedDateMillis ?: dateRange.end
                    val s = minOf(tempStartDate, end)
                    val e = maxOf(tempStartDate, end)
                    reportsViewModel.setCustomRange(s, e)
                    showEndPicker = false
                }) { Text("تطبيق") }
            },
            dismissButton = { TextButton(onClick = { showEndPicker = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state, title = { Text("إلى تاريخ", modifier = Modifier.padding(16.dp)) }) }
    }

    if (showCashDayPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = cashDay)
        DatePickerDialog(
            onDismissRequest = { showCashDayPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = state.selectedDateMillis ?: cashDay
                    cashDay = chosen
                    exportViewModel.setCashDay(chosen)
                    showCashDayPicker = false
                }) { Text("اختيار") }
            },
            dismissButton = { TextButton(onClick = { showCashDayPicker = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun ExportActionButtons(onPdf: () -> Unit, onCsv: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPdf, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("تصدير PDF")
        }
        OutlinedButton(onClick = onCsv, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.TableChart, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("تصدير CSV")
        }
    }
}

@Composable
private fun MiniStatCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun SheetRow(label: String, value: String, color: Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = color)
    }
}
