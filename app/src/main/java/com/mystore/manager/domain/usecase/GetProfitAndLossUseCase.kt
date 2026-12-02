// FILE: app/src/main/java/com/mystore/manager/domain/usecase/GetProfitAndLossUseCase.kt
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
