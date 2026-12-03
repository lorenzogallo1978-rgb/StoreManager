package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.dao.CategoryExpense
import com.mystore.manager.data.local.dao.CategorySales
import com.mystore.manager.data.local.dao.CustomerSales
import com.mystore.manager.data.local.dao.DailyTotal
import com.mystore.manager.data.local.dao.ProductProfit
import com.mystore.manager.data.local.dao.ReportDao
import com.mystore.manager.data.local.dao.TopProductSale
import com.mystore.manager.domain.model.BalanceSheetSummary
import com.mystore.manager.domain.model.ProfitAndLossSummary
import com.mystore.manager.domain.usecase.GetBalanceSheetUseCase
import com.mystore.manager.domain.usecase.GetProfitAndLossUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class ReportPeriod(val title: String) {
    TODAY("اليوم"),
    THIS_WEEK("هذا الأسبوع"),
    THIS_MONTH("هذا الشهر"),
    THIS_YEAR("هذه السنة"),
    CUSTOM("فترة مخصصة")
}

data class DateRange(val start: Long, val end: Long)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportDao: ReportDao,
    private val getProfitAndLoss: GetProfitAndLossUseCase,
    getBalanceSheet: GetBalanceSheetUseCase
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.THIS_MONTH)
    val selectedPeriod: StateFlow<ReportPeriod> = _selectedPeriod.asStateFlow()

    private val _dateRange = MutableStateFlow(
        DateRange(DateUtils.startOfMonth(), DateUtils.endOfMonth())
    )
    val dateRange: StateFlow<DateRange> = _dateRange.asStateFlow()

    val profitAndLoss: StateFlow<ProfitAndLossSummary> = _dateRange
        .flatMapLatest { r -> getProfitAndLoss(r.start, r.end) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ProfitAndLossSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L)
        )

    val balanceSheet: StateFlow<BalanceSheetSummary> = getBalanceSheet()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            BalanceSheetSummary(0L, 0L, 0L, 0L, 0L, 0L)
        )

    val topProducts: StateFlow<List<TopProductSale>> = _dateRange
        .flatMapLatest { r -> reportDao.getTopSellingProducts(r.start, r.end, 10) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leastProducts: StateFlow<List<TopProductSale>> = _dateRange
        .flatMapLatest { r -> reportDao.getLeastSellingProducts(r.start, r.end, 10) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productProfits: StateFlow<List<ProductProfit>> = _dateRange
        .flatMapLatest { r -> reportDao.getProductProfitability(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categorySales: StateFlow<List<CategorySales>> = _dateRange
        .flatMapLatest { r -> reportDao.getCategorySales(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topCustomers: StateFlow<List<CustomerSales>> = _dateRange
        .flatMapLatest { r -> reportDao.getTopCustomers(r.start, r.end, 20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expensesByCategory: StateFlow<List<CategoryExpense>> = _dateRange
        .flatMapLatest { r -> reportDao.getExpensesByCategory(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailySales: StateFlow<List<DailyTotal>> = _dateRange
        .flatMapLatest { r -> reportDao.getDailySales(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyProfit: StateFlow<List<DailyTotal>> = _dateRange
        .flatMapLatest { r -> reportDao.getDailyGrossProfit(r.start, r.end) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectPeriod(period: ReportPeriod) {
        _selectedPeriod.value = period
        val now = DateUtils.now()
        _dateRange.value = when (period) {
            ReportPeriod.TODAY -> DateRange(DateUtils.startOfDay(now), DateUtils.endOfDay(now))
            ReportPeriod.THIS_WEEK -> DateRange(DateUtils.startOfWeek(now), DateUtils.endOfWeek(now))
            ReportPeriod.THIS_MONTH -> DateRange(DateUtils.startOfMonth(now), DateUtils.endOfMonth(now))
            ReportPeriod.THIS_YEAR -> DateRange(DateUtils.startOfYear(now), DateUtils.endOfYear(now))
            ReportPeriod.CUSTOM -> _dateRange.value
        }
    }

    fun setCustomRange(startDate: Long, endDate: Long) {
        _selectedPeriod.value = ReportPeriod.CUSTOM
        _dateRange.value = DateRange(
            DateUtils.startOfDay(startDate),
            DateUtils.endOfDay(endDate)
        )
    }
}
