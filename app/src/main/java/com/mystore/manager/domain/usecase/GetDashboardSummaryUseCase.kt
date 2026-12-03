// FILE: app/src/main/java/com/mystore/manager/domain/usecase/GetDashboardSummaryUseCase.kt
package com.mystore.manager.domain.usecase

import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.domain.model.DashboardSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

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
        val accounts: List<CashAccountEntity>
    )

    private data class InventoryPart(
        val costVal: Long,
        val sellVal: Long,
        val lowCount: Int,
        val overdueCount: Int
    )
}
