package com.mystore.manager.domain.usecase

import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.domain.model.BalanceSheetSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * الميزانية المبسطة للمحل:
 * الأصول = النقدية في الصناديق + المخزون بسعر التكلفة + ديون لنا عند العملاء.
 * الخصوم = ديون علينا للموردين.
 * صافي رأس المال = الأصول - الخصوم.
 */
class GetBalanceSheetUseCase @Inject constructor(
    db: AppDatabase
) {
    private val cashDao = db.cashDao()
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()

    operator fun invoke(): Flow<BalanceSheetSummary> {
        return combine(
            cashDao.getTotalCashBalance(),
            productDao.getTotalInventoryCostValue(),
            customerDao.getTotalDebtsToCollect(),
            supplierDao.getTotalDebtsToPay()
        ) { cash, inventory, receivables, payables ->
            val cashTotal = cash ?: 0L
            val invTotal = inventory ?: 0L
            val recTotal = receivables ?: 0L
            val payTotal = payables ?: 0L
            val totalAssets = cashTotal + invTotal + recTotal
            BalanceSheetSummary(
                cashTotal = cashTotal,
                inventoryCostValue = invTotal,
                receivables = recTotal,
                totalAssets = totalAssets,
                payables = payTotal,
                netWorth = totalAssets - payTotal
            )
        }
    }
}
