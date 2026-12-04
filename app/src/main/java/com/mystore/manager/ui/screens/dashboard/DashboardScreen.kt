package com.mystore.manager.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.ui.components.ChartBarPoint
import com.mystore.manager.ui.components.DualBarChartCard
import com.mystore.manager.ui.components.QuickActionButton
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.components.SummaryKpiCard
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.theme.Teal700
import com.mystore.manager.ui.viewmodel.DashboardViewModel

@Composable
fun DashboardScreen(
    onNavigateToSale: () -> Unit,
    onNavigateToPurchase: () -> Unit,
    onNavigateToDebts: () -> Unit,
    onNavigateToCashAndExpenses: () -> Unit,
    onNavigateToLowStock: () -> Unit,
    onNavigateToCustomers: () -> Unit,
    onNavigateToSuppliers: () -> Unit,
    onNavigateToReports: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cur = settings.currencySymbol

    Scaffold(
        topBar = {
            StoreTopBar(
                title = settings.storeName,
                actions = {
                    IconButton(onClick = onNavigateToReports) {
                        Icon(Icons.Filled.Assessment, contentDescription = "التقارير والأرباح")
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "الإعدادات")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "عمليات سريعة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Filled.PointOfSale,
                    label = "بيع جديد",
                    color = Teal700,
                    onClick = onNavigateToSale,
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Filled.AddShoppingCart,
                    label = "فاتورة شراء",
                    color = InfoBlue,
                    onClick = onNavigateToPurchase,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Filled.Payments,
                    label = "تسجيل دفعة",
                    color = DebtOrange,
                    onClick = onNavigateToDebts,
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Filled.ReceiptLong,
                    label = "مصروف / صندوق",
                    color = LossRed,
                    onClick = onNavigateToCashAndExpenses,
                    modifier = Modifier.weight(1f)
                )
            }

            QuickActionButton(
                icon = Icons.Filled.Assessment,
                label = "التقارير والأرباح والميزانية",
                color = ProfitGreen,
                onClick = onNavigateToReports,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "ملخص اليوم والأرصدة",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "مبيعات اليوم",
                    value = MoneyUtils.format(summary.todaySales, cur),
                    icon = Icons.Filled.ShoppingBag,
                    accentColor = Teal700,
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiCard(
                    title = "صافي ربح اليوم",
                    value = MoneyUtils.format(summary.todayNetProfit, cur),
                    icon = Icons.Filled.TrendingUp,
                    accentColor = if (summary.todayNetProfit >= 0) ProfitGreen else LossRed,
                    subtitle = "الإجمالي: ${MoneyUtils.formatNumberOnly(summary.todayGrossProfit)}",
                    onClick = onNavigateToReports,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "مصروفات اليوم",
                    value = MoneyUtils.format(summary.todayExpenses, cur),
                    icon = Icons.Filled.AttachMoney,
                    accentColor = LossRed,
                    onClick = onNavigateToCashAndExpenses,
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiCard(
                    title = "رصيد الصناديق",
                    value = MoneyUtils.format(summary.totalCashBalance, cur),
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = InfoBlue,
                    subtitle = "${summary.cashAccounts.size} حساب",
                    onClick = onNavigateToCashAndExpenses,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "ديون لي (العملاء)",
                    value = MoneyUtils.format(summary.totalDebtsToCollect, cur),
                    icon = Icons.Filled.ArrowDownward,
                    accentColor = DebtOrange,
                    subtitle = if (summary.overdueInvoicesCount > 0) "${summary.overdueInvoicesCount} فاتورة متأخرة" else null,
                    onClick = onNavigateToDebts,
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiCard(
                    title = "ديون علي (الموردين)",
                    value = MoneyUtils.format(summary.totalDebtsToPay, cur),
                    icon = Icons.Filled.ArrowUpward,
                    accentColor = LossRed,
                    onClick = onNavigateToDebts,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "قيمة المخزون (تكلفة)",
                    value = MoneyUtils.format(summary.inventoryCostValue, cur),
                    icon = Icons.Filled.Inventory,
                    accentColor = Teal700,
                    subtitle = "بسعر البيع: ${MoneyUtils.formatNumberOnly(summary.inventorySellValue)}",
                    modifier = Modifier.weight(1f)
                )
                SummaryKpiCard(
                    title = "تنبيهات النواقص",
                    value = "${summary.lowStockCount} منتج",
                    icon = Icons.Filled.Warning,
                    accentColor = if (summary.lowStockCount > 0) DebtOrange else ProfitGreen,
                    onClick = onNavigateToLowStock,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Filled.People,
                    label = "العملاء",
                    color = Teal700,
                    onClick = onNavigateToCustomers,
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Filled.People,
                    label = "الموردون",
                    color = InfoBlue,
                    onClick = onNavigateToSuppliers,
                    modifier = Modifier.weight(1f)
                )
            }

            val profitByDay = summary.last7DaysProfit.associate { it.day to it.total }
            val chartPoints = summary.last7DaysSales.map { d ->
                ChartBarPoint(
                    label = d.day.takeLast(5),
                    primaryValue = d.total,
                    secondaryValue = profitByDay[d.day] ?: 0L
                )
            }
            DualBarChartCard(
                title = "المبيعات والأرباح (آخر 7 أيام)",
                points = chartPoints
            )

            if (recentLogs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "آخر العمليات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        recentLogs.take(5).forEachIndexed { idx, log ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = log.action,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = DateUtils.formatTimeOnly(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx < recentLogs.take(5).lastIndex) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
