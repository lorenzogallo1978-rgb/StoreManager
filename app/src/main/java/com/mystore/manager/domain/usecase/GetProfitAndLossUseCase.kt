package com.mystore.manager.domain.usecase

import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.domain.model.ProfitAndLossSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * حساب الأرباح والخسائر لفترة محددة:
 * - صافي المبيعات = إجمالي المبيعات - مرتجعات المبيعات
 * - تكلفة البضاعة المباعة = تكلفة فواتير البيع - تكلفة المرتجعات
 * - الربح الإجمالي = صافي المبيعات - تكلفة البضاعة المباعة
 * - صافي الربح = الربح الإجمالي - المصروفات + المدخولات الأخرى
 */
class GetProfitAndLossUseCase @Inject constructor(
    db: AppDatabase
) {
    private val reportDao = db.reportDao()
    private val returnDao = db.returnDao()
    private val expenseDao = db.expenseDao()
    private val incomeDao = db.incomeDao()

    operator fun invoke(startDate: Long, endDate: Long): Flow<ProfitAndLossSummary> {
        val salesPartFlow = combine(
            reportDao.getTotalSalesBetween(startDate, endDate),
            returnDao.getTotalReturnsBetween(InvoiceType.SALE, startDate, endDate),
            reportDao.getCostOfGoodsSoldBetween(startDate, endDate),
            returnDao.getTotalReturnsCostBetween(InvoiceType.SALE, startDate, endDate),
            reportDao.getTotalSaleDiscountsBetween(startDate, endDate)
        ) { sales, returns, cogs, returnsCost, discounts ->
            SalesTuple(
                grossSales = sales ?: 0L,
                saleReturns = returns ?: 0L,
                cogs = ((cogs ?: 0L) - (returnsCost ?: 0L)).coerceAtLeast(0L),
                discounts = discounts ?: 0L
            )
        }

        val otherPartFlow = combine(
            expenseDao.getTotalExpensesBetween(startDate, endDate),
            incomeDao.getTotalIncomeBetween(startDate, endDate),
            reportDao.getTotalPurchasesBetween(startDate, endDate)
        ) { expenses, otherIncome, purchases ->
            Triple(expenses ?: 0L, otherIncome ?: 0L, purchases ?: 0L)
        }

        return combine(salesPartFlow, otherPartFlow) { s, o ->
            val netSales = s.grossSales - s.saleReturns
            val grossProfit = netSales - s.cogs
            val expenses = o.first
            val otherIncome = o.second
            val netProfit = grossProfit - expenses + otherIncome

            ProfitAndLossSummary(
                startDate = startDate,
                endDate = endDate,
                grossSales = s.grossSales,
                saleReturns = s.saleReturns,
                netSales = netSales,
                saleDiscounts = s.discounts,
                costOfGoodsSold = s.cogs,
                grossProfit = grossProfit,
                totalExpenses = expenses,
                otherIncome = otherIncome,
                netProfit = netProfit,
                totalPurchases = o.third
            )
        }
    }

    private data class SalesTuple(
        val grossSales: Long,
        val saleReturns: Long,
        val cogs: Long,
        val discounts: Long
    )
}
```

---

### 11 من 12
```kotlin
// FILE: app/src/main/java/com/mystore/manager/domain/usecase/GetDashboardSummaryUseCase.kt
package com.mystore.manager.domain.usecase

import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.domain.model.DashboardSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * تجميع مؤشرات لوحة التحكم الحية (Live Dashboard).
 */
class GetDashboardSummaryUseCase @Inject constructor(
    db: AppDatabase,
    private val getProfitAndLoss: GetProfitAndLossUseCase
) {
    private val cashDao = db.cashDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val productDao = db.productDao()
    private val saleDao = db.saleDao()
    private val reportDao = db.reportDao()

    operator fun invoke(): Flow<DashboardSummary> {
        val now = DateUtils.now()
        val todayStart = DateUtils.startOfDay(now)
        val todayEnd = DateUtils.endOfDay(now)
        val weekAgoStart = DateUtils.startOfDay(DateUtils.plusDays(now, -6))

        val profitFlow = getProfitAndLoss(todayStart, todayEnd)

        val balancesFlow = combine(
            cashDao.getTotalCashBalance(),
            customerDao.getTotalDebtsToCollect(),
            supplierDao.getTotalDebtsToPay(),
            cashDao.getAllAccounts()
        ) { cash, toCollect, toPay, accounts ->
            BalancesPart(
                cash = cash ?: 0L,
                toCollect = toCollect ?: 0L,
                toPay = toPay ?: 0L,
                accounts = accounts
            )
        }

        val inventoryFlow = combine(
            productDao.getTotalInventoryCostValue(),
            productDao.getTotalInventorySellValue(),
            productDao.getLowStockCount(),
            saleDao.getOverdueInvoices(now)
        ) { costVal, sellVal, lowCount, overdue ->
            InventoryPart(
                costVal = costVal ?: 0L,
                sellVal = sellVal ?: 0L,
                lowCount = lowCount,
                overdueCount = overdue.size
            )
        }

        val chartsFlow = combine(
            reportDao.getDailySales(weekAgoStart, todayEnd),
            reportDao.getDailyGrossProfit(weekAgoStart, todayEnd)
        ) { dailySales, dailyProfit ->
            dailySales to dailyProfit
        }

        return combine(profitFlow, balancesFlow, inventoryFlow, chartsFlow) { pnl, bal, inv, charts ->
            DashboardSummary(
                todaySales = pnl.netSales,
                todayExpenses = pnl.totalExpenses,
                todayGrossProfit = pnl.grossProfit,
                todayNetProfit = pnl.netProfit,
                totalCashBalance = bal.cash,
                totalDebtsToCollect = bal.toCollect,
                totalDebtsToPay = bal.toPay,
                inventoryCostValue = inv.costVal,
                inventorySellValue = inv.sellVal,
                lowStockCount = inv.lowCount,
                overdueInvoicesCount = inv.overdueCount,
                cashAccounts = bal.accounts,
                last7DaysSales = charts.first,
                last7DaysProfit = charts.second
            )
        }
    }

    private data class BalancesPart(
        val cash: Long,
        val toCollect: Long,
        val toPay: Long,
        val accounts: List<com.mystore.manager.data.local.entity.CashAccountEntity>
    )

    private data class InventoryPart(
        val costVal: Long,
        val sellVal: Long,
        val lowCount: Int,
        val overdueCount: Int
    )
}
