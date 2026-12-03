package com.mystore.manager.ui.screens.invoices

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.PaymentStatusChip
import com.mystore.manager.ui.components.SearchBarField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.InfoBlue
import com.mystore.manager.ui.theme.Teal700
import com.mystore.manager.ui.viewmodel.InvoicesViewModel

@Composable
fun InvoicesListScreen(
    currencySymbol: String = "ل.س",
    onOpenSaleDetail: (Long) -> Unit,
    onOpenPurchaseDetail: (Long) -> Unit,
    onCreateSale: () -> Unit,
    onCreatePurchase: () -> Unit,
    viewModel: InvoicesViewModel = hiltViewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = المبيعات، 1 = المشتريات
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val saleInvoices = viewModel.saleInvoicesPaged.collectAsLazyPagingItems()
    val purchaseInvoices = viewModel.purchaseInvoicesPaged.collectAsLazyPagingItems()

    Scaffold(
        topBar = { StoreTopBar(title = "الفواتير") },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) onCreateSale() else onCreatePurchase() }
            ) {
                Icon(Icons.Filled.Add, contentDescription = "فاتورة جديدة")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("فواتير البيع", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("فواتير الشراء", fontWeight = FontWeight.Bold) }
                )
            }

            SearchBarField(
                query = filter.query,
                onQueryChange = { viewModel.updateFilter(query = it) },
                placeholder = "ابحث برقم الفاتورة...",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filter.status == null,
                        onClick = { viewModel.updateFilter(status = null) },
                        label = { Text("الكل") }
                    )
                }
                items(PaymentStatus.entries) { status ->
                    FilterChip(
                        selected = filter.status == status,
                        onClick = {
                            viewModel.updateFilter(
                                status = if (filter.status == status) null else status
                            )
                        },
                        label = { Text(status.title) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (selectedTab == 0) {
                if (saleInvoices.loadState.refresh is LoadState.NotLoading && saleInvoices.itemCount == 0) {
                    EmptyStateView(
                        icon = Icons.Filled.Receipt,
                        title = "لا توجد فواتير بيع",
                        subtitle = "اضغط + لإنشاء أول فاتورة بيع",
                        actionLabel = "بيع جديد",
                        onAction = onCreateSale
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(count = saleInvoices.itemCount) { index ->
                            val inv = saleInvoices[index]
                            if (inv != null) {
                                InvoiceSummaryCard(
                                    invoiceNumber = inv.invoiceNumber,
                                    date = inv.date,
                                    totalAmount = inv.totalAmount,
                                    paidAmount = inv.paidAmount,
                                    remainingAmount = inv.remainingAmount,
                                    status = inv.paymentStatus,
                                    currencySymbol = currencySymbol,
                                    accentColor = Teal700,
                                    onClick = { onOpenSaleDetail(inv.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                if (purchaseInvoices.loadState.refresh is LoadState.NotLoading && purchaseInvoices.itemCount == 0) {
                    EmptyStateView(
                        icon = Icons.Filled.Receipt,
                        title = "لا توجد فواتير شراء",
                        subtitle = "اضغط + لتسجيل فاتورة شراء من مورد",
                        actionLabel = "شراء جديد",
                        onAction = onCreatePurchase
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(count = purchaseInvoices.itemCount) { index ->
                            val inv = purchaseInvoices[index]
                            if (inv != null) {
                                InvoiceSummaryCard(
                                    invoiceNumber = inv.invoiceNumber,
                                    date = inv.date,
                                    totalAmount = inv.totalAmount,
                                    paidAmount = inv.paidAmount,
                                    remainingAmount = inv.remainingAmount,
                                    status = inv.paymentStatus,
                                    currencySymbol = currencySymbol,
                                    accentColor = InfoBlue,
                                    onClick = { onOpenPurchaseDetail(inv.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceSummaryCard(
    invoiceNumber: String,
    date: Long,
    totalAmount: Long,
    paidAmount: Long,
    remainingAmount: Long,
    status: PaymentStatus,
    currencySymbol: String,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = invoiceNumber,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                PaymentStatusChip(status = status)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = DateUtils.formatDateTime(date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "الإجمالي: ${MoneyUtils.format(totalAmount, currencySymbol)}",
                    fontWeight = FontWeight.Bold
                )
                if (remainingAmount > 0L) {
                    Text(
                        text = "المتبقي: ${MoneyUtils.format(remainingAmount, currencySymbol)}",
                        color = DebtOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = "المدفوع: ${MoneyUtils.format(paidAmount, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
