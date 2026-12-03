package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.data.local.dao.PaymentDao
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.SaleDao
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.repository.CashRepository
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.SupplierRepository
import com.mystore.manager.domain.usecase.DeletePaymentUseCase
import com.mystore.manager.domain.usecase.RecordPaymentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DebtsAndPaymentsViewModel @Inject constructor(
    customerRepository: CustomerRepository,
    supplierRepository: SupplierRepository,
    cashRepository: CashRepository,
    private val saleDao: SaleDao,
    private val purchaseDao: PurchaseDao,
    private val paymentDao: PaymentDao,
    private val recordPaymentUseCase: RecordPaymentUseCase,
    private val deletePaymentUseCase: DeletePaymentUseCase
) : ViewModel() {

    val debtors: StateFlow<List<CustomerEntity>> = customerRepository.getDebtors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creditors: StateFlow<List<SupplierEntity>> = supplierRepository.getCreditors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalDebtsToCollect: StateFlow<Long> = customerRepository.getTotalDebtsToCollect()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val totalDebtsToPay: StateFlow<Long> = supplierRepository.getTotalDebtsToPay()
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val overdueSaleInvoices: StateFlow<List<SaleInvoiceEntity>> =
        saleDao.getOverdueInvoices(DateUtils.now())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overduePurchaseInvoices: StateFlow<List<PurchaseInvoiceEntity>> =
        purchaseDao.getOverdueInvoices(DateUtils.now())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cashAccounts: StateFlow<List<CashAccountEntity>> = cashRepository.getAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPaymentsPaged: Flow<PagingData<PaymentEntity>> =
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
            paymentDao.getPaymentsPaged(null, null)
        }.flow.cachedIn(viewModelScope)

    private val _message = MutableStateFlow<Pair<String, Boolean>?>(null)
    val message: StateFlow<Pair<String, Boolean>?> = _message.asStateFlow()

    fun collectFromCustomer(
        customerId: Long,
        amount: Long,
        cashAccountId: Long,
        invoiceId: Long? = null,
        notes: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val res = recordPaymentUseCase.collectFromCustomer(
                customerId = customerId,
                amount = amount,
                cashAccountId = cashAccountId,
                invoiceId = invoiceId,
                notes = notes
            )) {
                is AppResult.Success -> {
                    _message.value = "تم تسجيل الدفعة وتحديث الرصيد" to false
                    onSuccess()
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun payToSupplier(
        supplierId: Long,
        amount: Long,
        cashAccountId: Long,
        invoiceId: Long? = null,
        notes: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val res = recordPaymentUseCase.payToSupplier(
                supplierId = supplierId,
                amount = amount,
                cashAccountId = cashAccountId,
                invoiceId = invoiceId,
                notes = notes
            )) {
                is AppResult.Success -> {
                    _message.value = "تم تسجيل السداد للمورد وتحديث الرصيد" to false
                    onSuccess()
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            when (val res = deletePaymentUseCase(paymentId)) {
                is AppResult.Success -> _message.value = "تم إلغاء الدفعة وعكس أثرها" to false
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun paymentsForPartyPaged(partyId: Long, partyType: PartyType): Flow<PagingData<PaymentEntity>> =
        Pager(PagingConfig(pageSize = 25, enablePlaceholders = false)) {
            paymentDao.getPaymentsPaged(partyType.name, partyId)
        }.flow.cachedIn(viewModelScope)

    fun clearMessage() {
        _message.value = null
    }
}
