package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.dao.CashDao
import com.mystore.manager.data.local.dao.CustomerDao
import com.mystore.manager.data.local.dao.ExpenseDao
import com.mystore.manager.data.local.dao.ProductDao
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.SaleDao
import com.mystore.manager.data.local.dao.SupplierDao
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.model.BalanceSheetSummary
import com.mystore.manager.domain.model.ProfitAndLossSummary
import com.mystore.manager.export.CsvExporter
import com.mystore.manager.pdf.ReportPdfGenerator
import com.mystore.manager.share.ShareHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel مكمل لتقارير المخزون، الديون والمتأخرات، المبيعات/المشتريات، الحركة اليومية للصندوق،
 * وتصدير جميع التقارير إلى PDF و CSV.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportExportViewModel @Inject constructor(
    productDao: ProductDao,
    customerDao: CustomerDao,
    supplierDao: SupplierDao,
    private val saleDao: SaleDao,
    private val purchaseDao: PurchaseDao,
    private val cashDao: CashDao,
    private val expenseDao: ExpenseDao,
    private val settingsDataStore: SettingsDataStore,
    private val csvExporter: CsvExporter,
    private val reportPdfGenerator: ReportPdfGenerator,
    private val shareHelper: ShareHelper
) : ViewModel() {

    private val _range = MutableStateFlow(DateRange(DateUtils.startOfMonth(), DateUtils.endOfMonth()))
    private val _cashDay = MutableStateFlow(DateUtils.now())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    val allProducts: StateFlow<List<ProductEntity>> = productDao.getAllProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> = productDao.getLowStockProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventoryCostTotal: StateFlow<Long> = productDao.getTotalInventoryCostValue()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val inventorySellTotal: StateFlow<Long> = productDao.getTotalInventorySellValue()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val debtors: StateFlow<List<CustomerEntity>> = customerDao.getDebtors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creditors: StateFlow<List<SupplierEntity>> = supplierDao.getCreditors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overdueSales: StateFlow<List<SaleInvoiceEntity>> = saleDao.getOverdueInvoices(DateUtils.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overduePurchases: StateFlow<List<PurchaseInvoiceEntity>> = purchaseDao.getOverdueInvoices(DateUtils.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salesInRange: StateFlow<List<SaleInvoiceEntity>> = _range
        .flatMapLatest { r -> saleDao.getInvoicesBetween(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchasesInRange: StateFlow<List<PurchaseInvoiceEntity>> = _range
        .flatMapLatest { r -> purchaseDao.getInvoicesBetween(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyCashTransactions: StateFlow<List<CashTransactionEntity>> = _cashDay
        .flatMapLatest { day ->
            cashDao.getTransactionsBetween(DateUtils.startOfDay(day), DateUtils.endOfDay(day))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyCashIn: StateFlow<Long> = _cashDay
        .flatMapLatest { day ->
            cashDao.getTotalInBetween(DateUtils.startOfDay(day), DateUtils.endOfDay(day), null)
        }
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val dailyCashOut: StateFlow<Long> = _cashDay
        .flatMapLatest { day ->
            cashDao.getTotalOutBetween(DateUtils.startOfDay(day), DateUtils.endOfDay(day), null)
        }
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    fun syncDateRange(start: Long, end: Long) {
        _range.value = DateRange(start, end)
    }

    fun setCashDay(dayTimestamp: Long) {
        _cashDay.value = dayTimestamp
    }

    // ==================== التصدير PDF & CSV ====================

    fun exportReport(
        asPdf: Boolean,
        filePrefix: String,
        title: String,
        subtitle: String,
        summaryRows: List<Pair<String, String>>,
        headers: List<String>,
        rows: List<List<String>>
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            if (asPdf) {
                val settings = settingsDataStore.current()
                when (val res = reportPdfGenerator.generateReportPdf(
                    filePrefix = filePrefix,
                    title = title,
                    subtitle = subtitle,
                    summaryRows = summaryRows,
                    headers = headers,
                    rows = rows,
                    settings = settings
                )) {
                    is AppResult.Success -> {
                        val open = shareHelper.openPdf(res.data)
                        if (open is AppResult.Error) {
                            shareHelper.shareFile(res.data, "application/pdf", title)
                        }
                    }
                    is AppResult.Error -> _message.value = res.message
                }
            } else {
                val csvRows = buildList {
                    if (summaryRows.isNotEmpty()) {
                        summaryRows.forEach { (k, v) -> add(listOf(k, v)) }
                        add(emptyList())
                    }
                    addAll(rows)
                }
                when (val res = csvExporter.exportTable(filePrefix, headers, csvRows)) {
                    is AppResult.Success -> {
                        shareHelper.shareFile(res.data, "text/csv", "تصدير $title (CSV)")
                    }
                    is AppResult.Error -> _message.value = res.message
                }
            }
            _isExporting.value = false
        }
    }

    fun exportProfitAndLoss(asPdf: Boolean, pnl: ProfitAndLossSummary, cur: String) {
        val summary = listOf(
            "إجمالي المبيعات" to MoneyUtils.format(pnl.grossSales, cur),
            "مرتجعات المبيعات" to MoneyUtils.format(pnl.saleReturns, cur),
            "صافي المبيعات" to MoneyUtils.format(pnl.netSales, cur),
            "الخصومات الممنوحة" to MoneyUtils.format(pnl.saleDiscounts, cur),
            "تكلفة البضاعة المباعة" to MoneyUtils.format(pnl.costOfGoodsSold, cur),
            "الربح الإجمالي" to MoneyUtils.format(pnl.grossProfit, cur),
            "إجمالي المصروفات" to MoneyUtils.format(pnl.totalExpenses, cur),
            "المدخولات الأخرى" to MoneyUtils.format(pnl.otherIncome, cur),
            "صافي الربح" to MoneyUtils.format(pnl.netProfit, cur),
            "إجمالي المشتريات" to MoneyUtils.format(pnl.totalPurchases, cur)
        )
        exportReport(
            asPdf = asPdf,
            filePrefix = "profit_and_loss",
            title = "تقرير الأرباح والخسائر",
            subtitle = "من ${DateUtils.formatDate(pnl.startDate)} إلى ${DateUtils.formatDate(pnl.endDate)}",
            summaryRows = emptyList(),
            headers = listOf("البند", "المبلغ"),
            rows = summary.map { listOf(it.first, it.second) }
        )
    }

    fun exportBalanceSheet(asPdf: Boolean, sheet: BalanceSheetSummary, cur: String) {
        val rows = listOf(
            listOf("النقدية في الصناديق والحسابات", "أصول", MoneyUtils.format(sheet.cashTotal, cur)),
            listOf("المخزون (بسعر التكلفة)", "أصول", MoneyUtils.format(sheet.inventoryCostValue, cur)),
            listOf("ديون لي عند العملاء", "أصول", MoneyUtils.format(sheet.receivables, cur)),
            listOf("إجمالي الأصول", "ملخص", MoneyUtils.format(sheet.totalAssets, cur)),
            listOf("ديون علي للموردين", "خصوم", MoneyUtils.format(sheet.payables, cur)),
            listOf("صافي رأس المال التقديري", "صافي", MoneyUtils.format(sheet.netWorth, cur))
        )
        exportReport(
            asPdf = asPdf,
            filePrefix = "balance_sheet",
            title = "الميزانية المبسطة للمحل",
            subtitle = "بتاريخ ${DateUtils.formatDate(DateUtils.now())}",
            summaryRows = emptyList(),
            headers = listOf("البند", "التصنيف", "القيمة"),
            rows = rows
        )
    }

    fun exportInventory(asPdf: Boolean, cur: String) {
        val list = allProducts.value
        val rows = list.map { p ->
            val costVal = (p.stockQuantity * p.buyPrice) / QuantityUtils.SCALE
            listOf(
                p.name,
                QuantityUtils.toDisplay(p.stockQuantity, p.unit.title),
                MoneyUtils.formatNumberOnly(p.buyPrice),
                MoneyUtils.formatNumberOnly(p.sellPrice),
                MoneyUtils.formatNumberOnly(costVal)
            )
        }
        exportReport(
            asPdf = asPdf,
            filePrefix = "inventory_report",
            title = "تقرير جرد وقيمة المخزون",
            subtitle = "عدد الأصناف: ${list.size} | النواقص: ${lowStockProducts.value.size}",
            summaryRows = listOf(
                "قيمة المخزون (تكلفة)" to MoneyUtils.format(inventoryCostTotal.value, cur),
                "قيمة المخزون (بسعر البيع)" to MoneyUtils.format(inventorySellTotal.value, cur)
            ),
            headers = listOf("المنتج", "الكمية", "سعر الشراء", "سعر البيع", "القيمة"),
            rows = rows
        )
    }

    fun exportDebts(asPdf: Boolean, cur: String) {
        val dList = debtors.value
        val cList = creditors.value
        val rows = buildList {
            dList.forEach { c ->
                add(listOf(c.name, "دين لي (عميل)", c.phone, MoneyUtils.formatNumberOnly(c.currentBalance)))
            }
            cList.forEach { s ->
                add(listOf(s.name, "دين علي (مورد)", s.phone, MoneyUtils.formatNumberOnly(s.currentBalance)))
            }
        }
        exportReport(
            asPdf = asPdf,
            filePrefix = "debts_report",
            title = "تقرير الديون والمتأخرات",
            subtitle = "فواتير بيع متأخرة: ${overdueSales.value.size} | شراء متأخرة: ${overduePurchases.value.size}",
            summaryRows = listOf(
                "إجمالي ديون لي" to MoneyUtils.format(dList.sumOf { it.currentBalance }, cur),
                "إجمالي ديون علي" to MoneyUtils.format(cList.sumOf { it.currentBalance }, cur)
            ),
            headers = listOf("الاسم", "النوع", "الهاتف", "المبلغ ($cur)"),
            rows = rows
        )
    }

    fun exportSalesAndPurchases(asPdf: Boolean, cur: String) {
        val sales = salesInRange.value
        val purchases = purchasesInRange.value
        val rows = buildList {
            sales.forEach { s ->
                add(listOf(s.invoiceNumber, "بيع", DateUtils.formatDate(s.date), MoneyUtils.formatNumberOnly(s.totalAmount), MoneyUtils.formatNumberOnly(s.remainingAmount)))
            }
            purchases.forEach { p ->
                add(listOf(p.invoiceNumber, "شراء", DateUtils.formatDate(p.date), MoneyUtils.formatNumberOnly(p.totalAmount), MoneyUtils.formatNumberOnly(p.remainingAmount)))
            }
        }
        exportReport(
            asPdf = asPdf,
            filePrefix = "sales_purchases_report",
            title = "تقرير المبيعات والمشتريات",
            subtitle = "من ${DateUtils.formatDate(_range.value.start)} إلى ${DateUtils.formatDate(_range.value.end)}",
            summaryRows = listOf(
                "إجمالي المبيعات (${sales.size})" to MoneyUtils.format(sales.sumOf { it.totalAmount }, cur),
                "إجمالي المشتريات (${purchases.size})" to MoneyUtils.format(purchases.sumOf { it.totalAmount }, cur)
            ),
            headers = listOf("رقم الفاتورة", "النوع", "التاريخ", "الإجمالي", "المتبقي"),
            rows = rows
        )
    }

    fun clearMessage() {
        _message.value = null
    }
}
