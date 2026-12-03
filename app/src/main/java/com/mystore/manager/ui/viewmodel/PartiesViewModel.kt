package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.model.PartyStatement
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.SupplierRepository
import com.mystore.manager.domain.usecase.GetPartyStatementUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PartiesViewModel @Inject constructor(
    private val customerRepository: CustomerRepository,
    private val supplierRepository: SupplierRepository,
    private val getPartyStatementUseCase: GetPartyStatementUseCase
) : ViewModel() {

    private val _customerQuery = MutableStateFlow("")
    val customerQuery: StateFlow<String> = _customerQuery.asStateFlow()

    private val _supplierQuery = MutableStateFlow("")
    val supplierQuery: StateFlow<String> = _supplierQuery.asStateFlow()

    private val _statement = MutableStateFlow<PartyStatement?>(null)
    val statement: StateFlow<PartyStatement?> = _statement.asStateFlow()

    private val _message = MutableStateFlow<Pair<String, Boolean>?>(null)
    val message: StateFlow<Pair<String, Boolean>?> = _message.asStateFlow()

    val customersPaged: Flow<PagingData<CustomerEntity>> = _customerQuery
        .flatMapLatest { q ->
            Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
                customerRepository.getCustomersPaged(q)
            }.flow
        }
        .cachedIn(viewModelScope)

    val suppliersPaged: Flow<PagingData<SupplierEntity>> = _supplierQuery
        .flatMapLatest { q ->
            Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
                supplierRepository.getSuppliersPaged(q)
            }.flow
        }
        .cachedIn(viewModelScope)

    fun setCustomerQuery(q: String) {
        _customerQuery.value = q
    }

    fun setSupplierQuery(q: String) {
        _supplierQuery.value = q
    }

    fun saveCustomer(customer: CustomerEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            when (val res = customerRepository.saveCustomer(customer)) {
                is AppResult.Success -> {
                    _message.value = "تم حفظ بيانات العميل" to false
                    onSaved(res.data)
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun deleteCustomer(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = customerRepository.deleteCustomer(id)) {
                is AppResult.Success -> {
                    _message.value = "تم حذف العميل" to false
                    onDeleted()
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun saveSupplier(supplier: SupplierEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            when (val res = supplierRepository.saveSupplier(supplier)) {
                is AppResult.Success -> {
                    _message.value = "تم حفظ بيانات المورد" to false
                    onSaved(res.data)
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun deleteSupplier(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = supplierRepository.deleteSupplier(id)) {
                is AppResult.Success -> {
                    _message.value = "تم حذف المورد" to false
                    onDeleted()
                }
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun loadCustomerStatement(customerId: Long) {
        viewModelScope.launch {
            when (val res = getPartyStatementUseCase.forCustomer(customerId)) {
                is AppResult.Success -> _statement.value = res.data
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun loadSupplierStatement(supplierId: Long) {
        viewModelScope.launch {
            when (val res = getPartyStatementUseCase.forSupplier(supplierId)) {
                is AppResult.Success -> _statement.value = res.data
                is AppResult.Error -> _message.value = res.message to true
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
