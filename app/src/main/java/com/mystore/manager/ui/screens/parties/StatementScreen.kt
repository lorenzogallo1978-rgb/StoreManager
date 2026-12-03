package com.mystore.manager.ui.screens.parties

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.domain.model.PartyStatement
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.PartiesViewModel

@Composable
fun StatementScreen(
    partyType: PartyType,
    partyId: Long,
    currencySymbol: String = "ل.س",
    onExportStatementPdf: ((PartyStatement, PartyType) -> Unit)? = null,
    onSendStatementWhatsApp: ((PartyStatement, PartyType) -> Unit)? = null,
    onBack: () -> Unit,
    viewModel: PartiesViewModel = hiltViewModel()
) {
    val statement by viewModel.statement.collectAsStateWithLifecycle()

    LaunchedEffect(partyType, partyId) {
        if (partyType == PartyType.CUSTOMER) {
            viewModel.loadCustomerStatement(partyId)
        } else {
            viewModel.loadSupplierStatement(partyId)
        }
    }

    Scaffold(
        topBar = {
            StoreTopBar(
                title = statement?.let { "كشف حساب: ${it.partyName}" } ?: "كشف الحساب",
                onBack = onBack
            )
        }
    ) { padding ->
        val st = statement
        if (st == null) {
            EmptyStateView(
                icon = Icons.Filled.ReceiptLong,
                title = "جاري تحميل كشف الحساب...",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(st.partyName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (st.partyPhone.isNotBlank()) {
                                Text("الهاتف: ${st.partyPhone}", style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي الفواتير:")
                                Text(MoneyUtils.format(st.totalInvoices, currencySymbol), fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي المدفوع:")
                                Text(MoneyUtils.format(st.totalPayments, currencySymbol), color = ProfitGreen, fontWeight = FontWeight.SemiBold)
                            }
                            if (st.totalReturns > 0L) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("المرتجعات:")
                                    Text(MoneyUtils.format(st.totalReturns, currencySymbol), color = LossRed)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("الرصيد الحالي:", fontWeight = FontWeight.Bold)
                                Text(
                                    MoneyUtils.format(st.currentBalance, currencySymbol),
                                    fontWeight = FontWeight.Bold,
                                    color = if (st.currentBalance > 0L) DebtOrange else ProfitGreen
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportStatementPdf?.invoke(st, partyType) },
                            enabled = onExportStatementPdf != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصدير PDF")
                        }
                        OutlinedButton(
                            onClick = { onSendStatementWhatsApp?.invoke(st, partyType) },
                            enabled = onSendStatementWhatsApp != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إرسال واتساب")
                        }
                    }
                }

                if (st.lines.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد حركات مسجلة لهذا الحساب بعد",
                            modifier = Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(st.lines) { line ->
                        Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${line.type.title} · ${line.referenceNumber}", fontWeight = FontWeight.Bold)
                                    Text(DateUtils.formatDate(line.date), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    line.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    if (line.debit > 0L) {
                                        Text("عليه: ${MoneyUtils.formatNumberOnly(line.debit)}", color = DebtOrange, style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        Text("له: ${MoneyUtils.formatNumberOnly(line.credit)}", color = ProfitGreen, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "الرصيد: ${MoneyUtils.format(line.runningBalance, currencySymbol)}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
