package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.ExpenseCategoryEntity
import com.mystore.manager.data.local.entity.ExpenseEntity
import com.mystore.manager.data.local.entity.IncomeEntity
import com.mystore.manager.domain.repository.CashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DailyCashSummary(
    val openingBalance: Long = 0L,
    val totalIn: Long = 0L,
    val totalOut: Long = 0L,
    val expectedClosing: Long = 0L
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CashAndExpensesViewModel @Inject constructor(
    private val cashRepository: CashRepository
) : ViewModel() {

    private val _selectedAccountId = MutableStateFlow<Long?>(null)
    val selectedAccountId: StateFlow<Long?> = _selectedAccountId.asStateFlow()

    private val _selectedExpenseCategoryId = MutableStateFlow<Long?>(null)
    val selectedExpenseCategoryId: StateFlow<Long?> = _selectedExpenseCategoryId.asStateFlow()

    private val _openingBalance = MutableStateFlow(0L)

    private val _message = MutableStateFlow<Pair<String, Boolean>?>(null)
    val message: StateFlow<Pair<String, Boolean>?> = _message.asStateFlow()

    val accounts: StateFlow<List<CashAccountEntity>> = cashRepository.getAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalBalance: StateFlow<Long> = cashRepository.getTotalCashBalance()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val expenseCategories: StateFlow<List<ExpenseCategoryEntity>> = cashRepository.getAllExpenseCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionsPaged: Flow<PagingData<CashTransactionEntity>> = _selectedAccountId
        .flatMapLatest { accId ->
            Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
                cashRepository.getTransactionsPaged(accId)
            }.flow
        }
        .cachedIn(viewModelScope)

    val expensesPaged: Flow<PagingData<ExpenseEntity>> = _selectedExpenseCategoryId
        .flatMapLatest { catId ->
            Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
                cashRepository.getExpensesPaged(catId, null, null)
            }.flow
        }
        .cachedIn(viewModelScope)

    val incomesPaged: Flow<PagingData<IncomeEntity>> =
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
            cashRepository.getIncomesPaged(null, null)
        }.flow.cachedIn(viewModelScope)

    val dailyCashSummary: StateFlow<DailyCashSummary> = _selectedAccountId
        .flatMapLatest { accId ->
            val start = DateUtils.startOfDay()
            val end = DateUtils.endOfDay()
            refreshOpeningBalance(accId ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID, start)
            combine(
                _openingBalance,
                cashRepository.getTotalInBetween(start, end, accId),
                cashRepository.getTotalOutBetween(start, end, accId)
            ) { opening, inTotal, outTotal ->
                val tIn = inTotal ?: 0L
                val tOut = outTotal ?: 0L
                DailyCashSummary(
                    openingBalance = opening,
                    totalIn = tIn,
                    totalOut = tOut,
                    expectedClosing = opening + tIn - tOut
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyCashSummary())

    private fun refreshOpeningBalance(accountId: Long, startOfDay: Long) {
        viewModelScope.launch {
            _openingBalance.value = cashRepository.getOpeningBalance(accountId, startOfDay)
        }
    }

    fun selectAccount(accountId: Long?) {
        _selectedAccountId.value = accountId
    }

    fun selectExpenseCategory(categoryId: Long?) {
        _selectedExpenseCategoryId.value = categoryId
    }

    fun saveAccount(account: CashAccountEntity) {
        viewModelScope.launch {
            when (val res = cashRepository.saveAccount(account)) {
                is AppResult.Success -> _message.value = "تم حفظ الحساب بنجاح" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun setDefaultAccount(id: Long) {
        viewModelScope.launch {
            when (val res = cashRepository.setDefaultAccount(id)) {
                is AppResult.Success -> _message.value = "تم تعيين الحساب الافتراضي" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun transferBetweenAccounts(fromId: Long, toId: Long, amount: Long, notes: String) {
        viewModelScope.launch {
            when (val res = cashRepository.transferBetweenAccounts(fromId, toId, amount, notes)) {
                is AppResult.Success -> _message.value = "تم التحويل بين الحسابات" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun closeDayWithActualBalance(accountId: Long, actualBalance: Long, notes: String) {
        viewModelScope.launch {
            when (val res = cashRepository.adjustAccountBalance(accountId, actualBalance, notes)) {
                is AppResult.Success -> _message.value = "تم إقفال الصندوق وتسوية الفروقات" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun saveExpenseCategory(category: ExpenseCategoryEntity) {
        viewModelScope.launch {
            when (val res = cashRepository.saveExpenseCategory(category)) {
                is AppResult.Success -> _message.value = "تم حفظ تصنيف المصروف" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun recordExpense(
        categoryId: Long,
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long = DateUtils.now(),
        notes: String = ""
    ) {
        viewModelScope.launch {
            when (val res = cashRepository.recordExpense(categoryId, title, amount, cashAccountId, date, notes)) {
                is AppResult.Success -> _message.value = "تم تسجيل المصروف" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            when (val res = cashRepository.deleteExpense(expenseId)) {
                is AppResult.Success -> _message.value = "تم إلغاء المصروف وإرجاع المبلغ للصندوق" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun recordIncome(
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long = DateUtils.now(),
        notes: String = ""
    ) {
        viewModelScope.launch {
            when (val res = cashRepository.recordIncome(title, amount, cashAccountId, date, notes)) {
                is AppResult.Success -> _message.value = "تم تسجيل الدخل الإضافي" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun deleteIncome(incomeId: Long) {
        viewModelScope.launch {
            when (val res = cashRepository.deleteIncome(incomeId)) {
                is AppResult.Success -> _message.value = "تم إلغاء الدخل الإضافي" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
