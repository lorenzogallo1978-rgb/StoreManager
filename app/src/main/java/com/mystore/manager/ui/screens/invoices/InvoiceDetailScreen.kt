package com.mystore.manager.ui.screens.invoices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateMapOf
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
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.domain.model.ReturnItemInput
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.PaymentStatusChip
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.InvoicesViewModel

@Composable
fun InvoiceDetailScreen(
    invoiceId: Long,
    invoiceType: InvoiceType,
    currencySymbol: String = "ل.س",
    onExportPdf: ((Long, InvoiceType) -> Unit)? = null,
    onSendWhatsApp: ((Long, InvoiceType) -> Unit)? = null,
    onPrintThermal: ((Long, InvoiceType) -> Unit)? = null,
    onBack: () -> Unit,
    viewModel: InvoicesViewModel = hiltViewModel()
) {
    val saleDetail by viewModel.saleDetail.collectAsStateWithLifecycle()
    val purchaseDetail by viewModel.purchaseDetail.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showReturnDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(invoiceId, invoiceType) {
        if (invoiceType == InvoiceType.SALE) {
            viewModel.loadSaleInvoiceDetail(invoiceId)
        } else {
            viewModel.loadPurchaseInvoiceDetail(invoiceId)
        }
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val isSale = invoiceType == InvoiceType.SALE
    val titleNumber = if (isSale) saleDetail.invoice?.invoiceNumber else purchaseDetail.invoice?.invoiceNumber

    Scaffold(
        topBar = {
            StoreTopBar(
                title = titleNumber ?: "تفاصيل الفاتورة",
                onBack = onBack,
                actions = {
                    if (titleNumber != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "إلغاء الفاتورة", tint = LossRed)
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (isSale) {
            val inv = saleDetail.invoice
            if (inv == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("جاري تحميل الفاتورة...")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    PaymentStatusChip(inv.paymentStatus)
                                }
                                Text("العميل: ${saleDetail.customer?.name ?: "زبون نقدي"}", fontWeight = FontWeight.SemiBold)
                                Text("التاريخ: ${DateUtils.formatDateTime(inv.date)}", style = MaterialTheme.typography.bodySmall)
                                inv.dueDate?.let {
                                    Text("تاريخ الاستحقاق: ${DateUtils.formatDate(it)}", style = MaterialTheme.typography.bodySmall, color = DebtOrange)
                                }
                                if (inv.notes.isNotBlank()) {
                                    Text("ملاحظات: ${inv.notes}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // أزرار المشاركة والطباعة والمرتجع
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExportPdf?.invoke(inv.id, InvoiceType.SALE) },
                                enabled = onExportPdf != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = { onSendWhatsApp?.invoke(inv.id, InvoiceType.SALE) },
                                enabled = onSendWhatsApp != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("واتساب")
                            }
                            OutlinedButton(
                                onClick = { onPrintThermal?.invoke(inv.id, InvoiceType.SALE) },
                                enabled = onPrintThermal != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("طباعة")
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("الأصناف (${saleDetail.items.size})", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                saleDetail.items.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.productName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${QuantityUtils.toDisplay(item.quantity, item.unit)} × ${MoneyUtils.formatNumberOnly(item.unitPrice)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (item.returnedQuantity > 0L) {
                                                Text(
                                                    "مرتجع: ${QuantityUtils.toDisplay(item.returnedQuantity, item.unit)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LossRed
                                                )
                                            }
                                        }
                                        Text(MoneyUtils.format(item.totalAmount, currencySymbol), fontWeight = FontWeight.Bold)
                                    }
                                    if (idx < saleDetail.items.lastIndex) HorizontalDivider()
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SummaryRow("المجموع الفرعي", MoneyUtils.format(inv.subtotal, currencySymbol))
                                if (inv.discountAmount > 0L) {
                                    SummaryRow("الخصم", "- ${MoneyUtils.format(inv.discountAmount, currencySymbol)}", DebtOrange)
                                }
                                if (inv.taxAmount > 0L) {
                                    SummaryRow("الضريبة (${inv.taxRate}%)", MoneyUtils.format(inv.taxAmount, currencySymbol))
                                }
                                HorizontalDivider()
                                SummaryRow("الإجمالي النهائي", MoneyUtils.format(inv.totalAmount, currencySymbol), MaterialTheme.colorScheme.primary, bold = true)
                                SummaryRow("المدفوع", MoneyUtils.format(inv.paidAmount, currencySymbol), ProfitGreen)
                                SummaryRow("المتبقي", MoneyUtils.format(inv.remainingAmount, currencySymbol), if (inv.remainingAmount > 0L) LossRed else ProfitGreen, bold = true)
                            }
                        }
                    }

                    if (saleDetail.items.any { it.quantity > it.returnedQuantity }) {
                        item {
                            OutlinedButton(
                                onClick = { showReturnDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AssignmentReturn, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تسجيل مرتجع مبيعات")
                            }
                        }
                    }

                    if (saleDetail.payments.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("الدفعات المسجلة", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    saleDetail.payments.forEach { p ->
                                        SummaryRow("${p.paymentNumber} · ${DateUtils.formatDate(p.date)}", MoneyUtils.format(p.amount, currencySymbol), ProfitGreen)
                                    }
                                }
                            }
                        }
                    }

                    if (saleDetail.returns.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("المرتجعات المرتبطة", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    saleDetail.returns.forEach { r ->
                                        SummaryRow("${r.returnNumber} · ${DateUtils.formatDate(r.date)}", MoneyUtils.format(r.totalAmount, currencySymbol), LossRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val inv = purchaseDetail.invoice
            if (inv == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("جاري تحميل فاتورة الشراء...")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    PaymentStatusChip(inv.paymentStatus)
                                }
                                Text("المورد: ${purchaseDetail.supplier?.name ?: "-"}", fontWeight = FontWeight.SemiBold)
                                if (inv.supplierInvoiceRef.isNotBlank()) {
                                    Text("مرجع المورد: ${inv.supplierInvoiceRef}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text("التاريخ: ${DateUtils.formatDateTime(inv.date)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("الأصناف (${purchaseDetail.items.size})", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                purchaseDetail.items.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.productName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${QuantityUtils.toDisplay(item.quantity, item.unit)} × ${MoneyUtils.formatNumberOnly(item.unitPrice)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (item.returnedQuantity > 0L) {
                                                Text(
                                                    "مرتجع: ${QuantityUtils.toDisplay(item.returnedQuantity, item.unit)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LossRed
                                                )
                                            }
                                        }
                                        Text(MoneyUtils.format(item.totalAmount, currencySymbol), fontWeight = FontWeight.Bold)
                                    }
                                    if (idx < purchaseDetail.items.lastIndex) HorizontalDivider()
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SummaryRow("المجموع", MoneyUtils.format(inv.subtotal, currencySymbol))
                                if (inv.discountAmount > 0L) SummaryRow("خصم مكتسب", "- ${MoneyUtils.format(inv.discountAmount, currencySymbol)}", ProfitGreen)
                                if (inv.shippingCost > 0L) SummaryRow("مصاريف نقل", MoneyUtils.format(inv.shippingCost, currencySymbol))
                                HorizontalDivider()
                                SummaryRow("الإجمالي النهائي", MoneyUtils.format(inv.totalAmount, currencySymbol), MaterialTheme.colorScheme.primary, bold = true)
                                SummaryRow("المدفوع", MoneyUtils.format(inv.paidAmount, currencySymbol), ProfitGreen)
                                SummaryRow("المتبقي للمورد", MoneyUtils.format(inv.remainingAmount, currencySymbol), if (inv.remainingAmount > 0L) LossRed else ProfitGreen, bold = true)
                            }
                        }
                    }

                    if (purchaseDetail.items.any { it.quantity > it.returnedQuantity }) {
                        item {
                            OutlinedButton(
                                onClick = { showReturnDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AssignmentReturn, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تسجيل مرتجع مشتريات")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReturnDialog) {
        val returnableRows = if (isSale) {
            saleDetail.items
                .filter { it.quantity > it.returnedQuantity }
                .map { Triple(it.id, it.productId, "${it.productName} (متاح: ${QuantityUtils.toDisplay(it.quantity - it.returnedQuantity, it.unit)})") }
        } else {
            purchaseDetail.items
                .filter { it.quantity > it.returnedQuantity }
                .map { Triple(it.id, it.productId, "${it.productName} (متاح: ${QuantityUtils.toDisplay(it.quantity - it.returnedQuantity, it.unit)})") }
        }

        ReturnItemsDialog(
            rows = returnableRows,
            onConfirm = { inputs, notes ->
                val accId = if (isSale) {
                    saleDetail.invoice?.cashAccountId ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID
                } else {
                    purchaseDetail.invoice?.cashAccountId ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID
                }
                if (isSale) {
                    viewModel.createSaleReturn(invoiceId, inputs, accId, notes)
                } else {
                    viewModel.createPurchaseReturn(invoiceId, inputs, accId, notes)
                }
                showReturnDialog = false
            },
            onDismiss = { showReturnDialog = false }
        )
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "إلغاء الفاتورة",
            message = "هل أنت متأكد من إلغاء هذه الفاتورة؟ سيتم عكس حركة المخزون والصندوق ورصيد العميل/المورد.",
            confirmText = "نعم، إلغاء الفاتورة",
            onConfirm = {
                if (isSale) viewModel.deleteSaleInvoice(invoiceId) { onBack() }
                else viewModel.deletePurchaseInvoice(invoiceId) { onBack() }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun ReturnItemsDialog(
    rows: List<Triple<Long, Long, String>>,
    onConfirm: (List<ReturnItemInput>, String) -> Unit,
    onDismiss: () -> Unit
) {
    val qtyMap = remember { mutableStateMapOf<Long, String>() }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل مرتجع", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rows.size) { i ->
                    val (itemId, _, label) = rows[i]
                    LabeledNumberField(
                        value = qtyMap[itemId] ?: "",
                        onValueChange = { qtyMap[itemId] = it },
                        label = label,
                        allowDecimal = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("سبب الإرجاع (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val inputs = rows.mapNotNull { (itemId, prodId, _) ->
                    val q = QuantityUtils.parseFromInput(qtyMap[itemId] ?: "")
                    if (q > 0L) ReturnItemInput(itemId, prodId, q) else null
                }
                onConfirm(inputs, notes)
            }) { Text("تأكيد المرتجع") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
