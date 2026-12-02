package com.mystore.manager.domain.model

import com.mystore.manager.data.local.dao.DailyTotal
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.ProductEntity

/** صنف داخل سلة البيع. */
data class SaleCartItem(
    val product: ProductEntity,
    val quantity: Long,             // بالميلي (1000 = 1 قطعة)
    val unitPrice: Long,            // سعر البيع للوحدة
    val discountAmount: Long = 0L   // خصم على الصنف
)

/** مسودة فاتورة بيع قبل الحفظ. */
data class SaleDraft(
    val customerId: Long,
    val items: List<SaleCartItem>,
    val invoiceDiscount: Long = 0L,
    val isDiscountPercentage: Boolean = false,
    val discountPercentage: Double = 0.0,
    val applyTax: Boolean = false,
    val taxRate: Double = 0.0,
    val paymentType: PaymentType = PaymentType.CASH,
    val paidAmount: Long = 0L,
    val cashAccountId: Long,
    val dueDate: Long? = null,
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val ignoreCreditLimit: Boolean = false
)

/** نتيجة تحذير الحد الائتماني عند الحاجة لتأكيد المالك. */
data class CreditLimitExceededException(
    val customerName: String,
    val currentDebt: Long,
    val newDebt: Long,
    val creditLimit: Long
) : IllegalStateException("تجاوز الحد الائتماني للعميل $customerName")

/** صنف داخل سلة الشراء. */
data class PurchaseCartItem(
    val product: ProductEntity,
    val quantity: Long,             // بالميلي
    val unitPrice: Long             // سعر الشراء للوحدة
)

/** مسودة فاتورة شراء قبل الحفظ. */
data class PurchaseDraft(
    val supplierId: Long,
    val supplierInvoiceRef: String = "",
    val items: List<PurchaseCartItem>,
    val discountAmount: Long = 0L,
    val shippingCost: Long = 0L,
    val paymentType: PaymentType = PaymentType.CASH,
    val paidAmount: Long = 0L,
    val cashAccountId: Long,
    val dueDate: Long? = null,
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val allowNegativeCash: Boolean = false
)

/** سطر مرتجع (بيع أو شراء). */
data class ReturnItemInput(
    val originalItemId: Long,
    val productId: Long,
    val quantity: Long              // بالميلي
)

/** نوع السطر في كشف الحساب. */
enum class StatementEntryType(val title: String) {
    INVOICE("فاتورة"),
    PAYMENT("دفعة"),
    RETURN("مرتجع")
}

/** سطر واحد في كشف حساب عميل أو مورد. */
data class StatementLine(
    val date: Long,
    val type: StatementEntryType,
    val referenceNumber: String,
    val description: String,
    val debit: Long,                // عليه / لنا (يزيد الرصيد)
    val credit: Long,               // له / سداد (ينقص الرصيد)
    val runningBalance: Long,
    val refId: Long
)

/** كشف حساب تفصيلي لعميل أو مورد. */
data class PartyStatement(
    val partyId: Long,
    val partyName: String,
    val partyPhone: String,
    val totalInvoices: Long,
    val totalReturns: Long,
    val totalPayments: Long,
    val currentBalance: Long,
    val lines: List<StatementLine>
)

/** ملخص الأرباح والخسائر لفترة زمنية. */
data class ProfitAndLossSummary(
    val startDate: Long,
    val endDate: Long,
    val grossSales: Long,
    val saleReturns: Long,
    val netSales: Long,
    val saleDiscounts: Long,
    val costOfGoodsSold: Long,
    val grossProfit: Long,
    val totalExpenses: Long,
    val otherIncome: Long,
    val netProfit: Long,
    val totalPurchases: Long
)

/** ملخص لوحة التحكم (Dashboard). */
data class DashboardSummary(
    val todaySales: Long = 0L,
    val todayExpenses: Long = 0L,
    val todayGrossProfit: Long = 0L,
    val todayNetProfit: Long = 0L,
    val totalCashBalance: Long = 0L,
    val totalDebtsToCollect: Long = 0L,
    val totalDebtsToPay: Long = 0L,
    val inventoryCostValue: Long = 0L,
    val inventorySellValue: Long = 0L,
    val lowStockCount: Int = 0,
    val overdueInvoicesCount: Int = 0,
    val cashAccounts: List<CashAccountEntity> = emptyList(),
    val last7DaysSales: List<DailyTotal> = emptyList(),
    val last7DaysProfit: List<DailyTotal> = emptyList()
)

/** الميزانية المبسطة للمحل. */
data class BalanceSheetSummary(
    val cashTotal: Long,
    val inventoryCostValue: Long,
    val receivables: Long,          // ديون لي
    val totalAssets: Long,          // إجمالي الأصول
    val payables: Long,             // ديون علي
    val netWorth: Long              // صافي رأس المال
)
