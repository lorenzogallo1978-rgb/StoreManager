package com.mystore.manager.domain.repository

import androidx.paging.PagingSource
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.ExpenseCategoryEntity
import com.mystore.manager.data.local.entity.ExpenseEntity
import com.mystore.manager.data.local.entity.IncomeEntity
import kotlinx.coroutines.flow.Flow

interface CashRepository {
    // الحسابات
    fun getAllAccounts(): Flow<List<CashAccountEntity>>
    suspend fun getDefaultAccount(): CashAccountEntity?
    fun getTotalCashBalance(): Flow<Long?>
    suspend fun saveAccount(account: CashAccountEntity): AppResult<Long>
    suspend fun setDefaultAccount(id: Long): AppResult<Unit>
    suspend fun deleteAccount(id: Long): AppResult<Unit>
    suspend fun adjustAccountBalance(accountId: Long, actualBalance: Long, notes: String): AppResult<Unit>
    suspend fun transferBetweenAccounts(fromId: Long, toId: Long, amount: Long, notes: String): AppResult<Unit>

    // الحركات النقدية
    fun getTransactionsPaged(accountId: Long?): PagingSource<Int, CashTransactionEntity>
    fun getTransactionsBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<List<CashTransactionEntity>>
    fun getTotalInBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?>
    fun getTotalOutBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?>
    suspend fun getOpeningBalance(accountId: Long, startOfDay: Long): Long

    // المصروفات
    fun getAllExpenseCategories(): Flow<List<ExpenseCategoryEntity>>
    suspend fun saveExpenseCategory(category: ExpenseCategoryEntity): AppResult<Long>
    suspend fun deleteExpenseCategory(id: Long): AppResult<Unit>
    fun getExpensesPaged(categoryId: Long?, startDate: Long?, endDate: Long?): PagingSource<Int, ExpenseEntity>
    suspend fun recordExpense(
        categoryId: Long,
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long,
        notes: String
    ): AppResult<Long>
    suspend fun deleteExpense(expenseId: Long): AppResult<Unit>

    // المدخولات الإضافية
    fun getIncomesPaged(startDate: Long?, endDate: Long?): PagingSource<Int, IncomeEntity>
    suspend fun recordIncome(
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long,
        notes: String
    ): AppResult<Long>
    suspend fun deleteIncome(incomeId: Long): AppResult<Unit>
}
