package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.dao.PaymentDao
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.ReturnDao
import com.mystore.manager.data.local.dao.SaleDao
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.PurchaseItemEntity
import com.mystore.manager.data.local.entity.ReturnInvoiceEntity
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SaleItemEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.model.ReturnItemInput
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.SupplierRepository
import com.mystore.manager.domain.usecase.CreatePurchaseReturnUseCase
import com.mystore.manager.domain.usecase.CreateSaleReturnUseCase
import com.mystore.manager.domain.usecase.DeleteInvoiceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InvoiceFilter(
    val query: String = "",
    val status: PaymentStatus? = null,
    val startDate: Long? = null,
    val endDate: Long? = null
)

data class SaleInvoiceDetailState(
    val invoice: SaleInvoiceEntity? = null,
    val customer: CustomerEntity? = null,
    val items: List<SaleItemEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val returns: List<ReturnInvoiceEntity> = emptyList()
)

data class PurchaseInvoiceDetailState(
    val invoice: PurchaseInvoiceEntity? = null,
    val supplier: SupplierEntity? = null,
    val items: List<PurchaseItemEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val returns: List<ReturnInvoiceEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InvoicesViewModel @Inject constructor(
    private val saleDao: SaleDao,
    private val purchaseDao: PurchaseDao,
    private val paymentDao: PaymentDao,
    private val returnDao: ReturnDao,
    private val customerRepository: CustomerRepository,
    private val supplierRepository: SupplierRepository,
    private val createSaleReturnUseCase: CreateSaleReturnUseCase,
    private val createPurchaseReturnUseCase: CreatePurchaseReturnUseCase,
    private val deleteInvoiceUseCase: DeleteInvoiceUseCase
) : ViewModel() {

    private val _filter = MutableStateFlow(InvoiceFilter())
    val filter: StateFlow<InvoiceFilter> = _filter.asStateFlow()

    private val _saleDetail = MutableStateFlow(SaleInvoiceDetailState())
    val saleDetail: StateFlow<SaleInvoiceDetailState> = _saleDetail.asStateFlow()

    private val _purchaseDetail = MutableStateFlow(PurchaseInvoiceDetailState())
    val purchaseDetail: StateFlow<PurchaseInvoiceDetailState> = _purchaseDetail.asStateFlow()

    private val _actionMessage = MutableStateFlow<Pair<String, Boolean>?>(null)
    val actionMessage: StateFlow<Pair<String, Boolean>?> = _actionMessage.asStateFlow()

    val saleInvoicesPaged: Flow<PagingData<SaleInvoiceEntity>> = _filter
        .flatMapLatest { f ->
            val q = f.query.trim().takeIf { it.isNotEmpty() }
            Pager(PagingConfig(pageSize = 25, enablePlaceholders = false)) {
                saleDao.getInvoicesPaged(null, f.status?.name, f.startDate, f.endDate, q)
            }.flow
        }
        .cachedIn(viewModelScope)

    val purchaseInvoicesPaged: Flow<PagingData<PurchaseInvoiceEntity>> = _filter
        .flatMapLatest { f ->
            val q = f.query.trim().takeIf { it.isNotEmpty() }
            Pager(PagingConfig(pageSize = 25, enablePlaceholders = false)) {
                purchaseDao.getInvoicesPaged(null, f.status?.name, f.startDate, f.endDate, q)
            }.flow
        }
        .cachedIn(viewModelScope)

    fun updateFilter(
        query: String = _filter.value.query,
        status: PaymentStatus? = _filter.value.status,
        startDate: Long? = _filter.value.startDate,
        endDate: Long? = _filter.value.endDate
    ) {
        _filter.value = InvoiceFilter(query, status, startDate, endDate)
    }

    fun resetFilter() {
        _filter.value = InvoiceFilter()
    }

    fun loadSaleInvoiceDetail(invoiceId: Long) {
        viewModelScope.launch {
            saleDao.getInvoiceByIdFlow(invoiceId)
                .flatMapLatest { inv ->
                    if (inv == null) {
                        flowOf(SaleInvoiceDetailState())
                    } else {
                        val customer = customerRepository.getCustomerById(inv.customerId)
                        combine(
                            saleDao.getInvoiceItems(invoiceId),
                            paymentDao.getPaymentsForInvoice(invoiceId, InvoiceType.SALE),
                            returnDao.getReturnsForInvoice(invoiceId, InvoiceType.SALE)
                        ) { items, payments, returns ->
                            SaleInvoiceDetailState(inv, customer, items, payments, returns)
                        }
                    }
                }
                .collect { _saleDetail.value = it }
        }
    }

    fun loadPurchaseInvoiceDetail(invoiceId: Long) {
        viewModelScope.launch {
            purchaseDao.getInvoiceByIdFlow(invoiceId)
                .flatMapLatest { inv ->
                    if (inv == null) {
                        flowOf(PurchaseInvoiceDetailState())
                    } else {
                        val supplier = supplierRepository.getSupplierById(inv.supplierId)
                        combine(
                            purchaseDao.getInvoiceItems(invoiceId),
                            paymentDao.getPaymentsForInvoice(invoiceId, InvoiceType.PURCHASE),
                            returnDao.getReturnsForInvoice(invoiceId, InvoiceType.PURCHASE)
                        ) { items, payments, returns ->
                            PurchaseInvoiceDetailState(inv, supplier, items, payments, returns)
                        }
                    }
                }
                .collect { _purchaseDetail.value = it }
        }
    }

    fun createSaleReturn(
        invoiceId: Long,
        items: List<ReturnItemInput>,
        cashAccountId: Long,
        notes: String
    ) {
        viewModelScope.launch {
            when (val res = createSaleReturnUseCase(invoiceId, items, cashAccountId, notes)) {
                is AppResult.Success -> _actionMessage.value = "تم تسجيل مرتجع المبيعات بنجاح" to false
                is AppResult.Error -> _actionMessage.value = res.message to true
            }
        }
    }

    fun createPurchaseReturn(
        invoiceId: Long,
        items: List<ReturnItemInput>,
        cashAccountId: Long,
        notes: String
    ) {
        viewModelScope.launch {
            when (val res = createPurchaseReturnUseCase(invoiceId, items, cashAccountId, notes)) {
                is AppResult.Success -> _actionMessage.value = "تم تسجيل مرتجع المشتريات بنجاح" to false
                is AppResult.Error -> _actionMessage.value = res.message to true
            }
        }
    }

    fun deleteSaleInvoice(invoiceId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = deleteInvoiceUseCase.deleteSaleInvoice(invoiceId)) {
                is AppResult.Success -> {
                    _actionMessage.value = "تم إلغاء الفاتورة وعكس قيودها" to false
                    onDeleted()
                }
                is AppResult.Error -> _actionMessage.value = res.message to true
            }
        }
    }

    fun deletePurchaseInvoice(invoiceId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = deleteInvoiceUseCase.deletePurchaseInvoice(invoiceId)) {
                is AppResult.Success -> {
                    _actionMessage.value = "تم إلغاء فاتورة الشراء وعكس قيودها" to false
                    onDeleted()
                }
                is AppResult.Error -> _actionMessage.value = res.message to true
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}
