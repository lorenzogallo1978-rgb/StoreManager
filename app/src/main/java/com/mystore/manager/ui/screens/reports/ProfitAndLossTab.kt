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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.dao.CategorySales
import com.mystore.manager.data.local.dao.CustomerSales
import com.mystore.manager.data.local.dao.DailyTotal
import com.mystore.manager.data.local.dao.ProductProfit
import com.mystore.manager.data.local.dao.TopProductSale
import com.mystore.manager.domain.model.ProfitAndLossSummary
import com.mystore.manager.ui.components.ChartBarPoint
import com.mystore.manager.ui.components.DualBarChartCard
import com.mystore.manager.ui.components.LabeledProgressRow
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.theme.Teal700

/**
 * تبويب الأرباح والخسائر المفصّل:
 * - قائمة الدخل المحاسبية (صافي المبيعات - التكلفة = الربح الإجمالي - المصروفات + المدخولات = صافي الربح).
 * - رسم بياني للمبيعات والأرباح.
 * - ربحية كل منتج، التصنيف، العميل، وأفضل/أسوأ المنتجات مبيعاً.
 */
@Composable
fun ProfitAndLossTab(
    pnl: ProfitAndLossSummary,
    dailySales: List<DailyTotal>,
    dailyProfit: List<DailyTotal>,
    topProducts: List<TopProductSale>,
    leastProducts: List<TopProductSale>,
    productProfits: List<ProductProfit>,
    categorySales: List<CategorySales>,
    topCustomers: List<CustomerSales>,
    currencySymbol: String,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // أزرار التصدير
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportPdf, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تصدير PDF")
                }
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.TableChart, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تصدير CSV")
                }
            }
        }

        // بطاقة صافي الربح وقائمة الدخل
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = (if (pnl.netProfit >= 0L) ProfitGreen else LossRed).copy(alpha = 0.08f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("صافي الربح للفترة", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = MoneyUtils.format(pnl.netProfit, currencySymbol),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (pnl.netProfit >= 0L) ProfitGreen else LossRed
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PnlLine("إجمالي المبيعات", MoneyUtils.format(pnl.grossSales, currencySymbol), Teal700)
                    PnlLine("(-) مرتجعات المبيعات", MoneyUtils.format(pnl.saleReturns, currencySymbol), LossRed)
                    PnlLine("= صافي المبيعات", MoneyUtils.format(pnl.netSales, currencySymbol), Teal700, bold = true)
                    PnlLine("(-) تكلفة البضاعة المباعة", MoneyUtils.format(pnl.costOfGoodsSold, currencySymbol), DebtOrange)
                    PnlLine("= الربح الإجمالي", MoneyUtils.format(pnl.grossProfit, currencySymbol), ProfitGreen, bold = true)
                    PnlLine("(-) المصروفات التشغيلية", MoneyUtils.format(pnl.totalExpenses, currencySymbol), LossRed)
                    PnlLine("(+) مدخولات أخرى", MoneyUtils.format(pnl.otherIncome, currencySymbol), InfoBlue)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PnlLine("إجمالي المشتريات في الفترة", MoneyUtils.format(pnl.totalPurchases, currencySymbol), MaterialTheme.colorScheme.onSurfaceVariant)
                    if (pnl.saleDiscounts > 0L) {
                        PnlLine("الخصومات الممنوحة", MoneyUtils.format(pnl.saleDiscounts, currencySymbol), DebtOrange)
                    }
                }
            }
        }

        // الرسم البياني
        item {
            val profitMap = dailyProfit.associate { it.day to it.total }
            val points = dailySales.takeLast(10).map { d ->
                ChartBarPoint(
                    label = d.day.takeLast(5),
                    primaryValue = d.total,
                    secondaryValue = profitMap[d.day] ?: 0L
                )
            }
            DualBarChartCard(title = "تطور المبيعات والأرباح", points = points)
        }

        // المبيعات والأرباح حسب التصنيف
        if (categorySales.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("المبيعات والربحية حسب التصنيف", fontWeight = FontWeight.Bold)
                        val maxRev = categorySales.maxOf { it.revenue.coerceAtLeast(1L) }
                        categorySales.forEach { cat ->
                            LabeledProgressRow(
                                label = "${cat.categoryName} (ربح: ${MoneyUtils.formatNumberOnly(cat.profit)})",
                                amount = cat.revenue,
                                maxAmount = maxRev,
                                currencySymbol = currencySymbol
                            )
                        }
                    }
                }
            }
        }

        // ربحية المنتجات
        if (productProfits.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("أكثر المنتجات تحقيقاً للربح", fontWeight = FontWeight.Bold)
                        productProfits.take(10).forEachIndexed { idx, p ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${p.productName}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "الكمية: ${QuantityUtils.toDisplayNumberOnly(p.quantitySold)} · مبيعات: ${MoneyUtils.formatNumberOnly(p.revenue)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    MoneyUtils.format(p.profit, currencySymbol),
                                    fontWeight = FontWeight.Bold,
                                    color = if (p.profit >= 0L) ProfitGreen else LossRed
                                )
                            }
                            if (idx < minOf(productProfits.size, 10) - 1) HorizontalDivider()
                        }
                    }
                }
            }
        }

        // أفضل وأسوأ المنتجات مبيعاً
        if (topProducts.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("الأكثر مبيعاً", fontWeight = FontWeight.Bold, color = ProfitGreen)
                        topProducts.take(5).forEach { p ->
                            PnlLine("${p.productName} (${QuantityUtils.toDisplayNumberOnly(p.totalQuantitySold)})", MoneyUtils.format(p.totalRevenue, currencySymbol), ProfitGreen)
                        }
                        if (leastProducts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("الأقل مبيعاً", fontWeight = FontWeight.Bold, color = DebtOrange)
                            leastProducts.take(5).forEach { p ->
                                PnlLine("${p.productName} (${QuantityUtils.toDisplayNumberOnly(p.totalQuantitySold)})", MoneyUtils.format(p.totalRevenue, currencySymbol), DebtOrange)
                            }
                        }
                    }
                }
            }
        }

        // ربحية العملاء
        if (topCustomers.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("أفضل العملاء", fontWeight = FontWeight.Bold)
                        topCustomers.take(10).forEachIndexed { idx, c ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${c.customerName}", fontWeight = FontWeight.SemiBold)
                                    Text("${c.invoicesCount} فاتورة", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                    Text(MoneyUtils.format(c.revenue, currencySymbol), fontWeight = FontWeight.Bold)
                                    Text("ربح: ${MoneyUtils.formatNumberOnly(c.profit)}", style = MaterialTheme.typography.labelSmall, color = ProfitGreen)
                                }
                            }
                            if (idx < minOf(topCustomers.size, 10) - 1) HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PnlLine(
    label: String,
    value: String,
    color: Color,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = color)
    }
}
