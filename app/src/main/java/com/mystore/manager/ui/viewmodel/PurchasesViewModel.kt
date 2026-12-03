package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.model.PurchaseCartItem
import com.mystore.manager.domain.model.PurchaseDraft
import com.mystore.manager.domain.repository.CashRepository
import com.mystore.manager.domain.repository.ProductRepository
import com.mystore.manager.domain.repository.SupplierRepository
import com.mystore.manager.domain.usecase.CreatePurchaseUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PurchasesUiState(
    val selectedSupplier: SupplierEntity? = null,
    val supplierInvoiceRef: String = "",
    val items: List<PurchaseCartItem> = emptyList(),
    val discountAmount: Long = 0L,
    val shippingCost: Long = 0L,
    val paymentType: PaymentType = PaymentType.CASH,
    val paidAmount: Long = 0L,
    val cashAccountId: Long = DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID,
    val dueDate: Long? = null,
    val notes: String = "",
    val searchResults: List<ProductEntity> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedInvoiceId: Long? = null
) {
    val subtotal: Long
        get() = items.sumOf { QuantityUtils.lineTotal(it.unitPrice, it.quantity) }

    val totalAmount: Long
        get() = (subtotal - discountAmount.coerceIn(0L, subtotal) + shippingCost.coerceAtLeast(0L)).coerceAtLeast(0L)

    val effectivePaid: Long
        get() = when (paymentType) {
            PaymentType.CASH, PaymentType.BANK_TRANSFER -> totalAmount
            PaymentType.CREDIT -> 0L
            PaymentType.PARTIAL -> paidAmount.coerceIn(0L, totalAmount)
        }

    val remainingAmount: Long
        get() = (totalAmount - effectivePaid).coerceAtLeast(0L)
}

@HiltViewModel
class PurchasesViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val supplierRepository: SupplierRepository,
    private val cashRepository: CashRepository,
    private val createPurchaseUseCase: CreatePurchaseUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(PurchasesUiState())
    val uiState: StateFlow<PurchasesUiState> = _uiState.asStateFlow()

    val suppliers: StateFlow<List<SupplierEntity>> = supplierRepository.getAllSuppliers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cashAccounts: StateFlow<List<CashAccountEntity>> = cashRepository.getAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        resetDefaults()
    }

    private fun resetDefaults() {
        viewModelScope.launch {
            val defaultAccount = cashRepository.getDefaultAccount()
            _uiState.value = PurchasesUiState(
                cashAccountId = defaultAccount?.id ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID
            )
        }
    }

    fun searchProducts(query: String) {
        viewModelScope.launch {
            val results = productRepository.searchProducts(query, 25)
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    fun addProductByBarcode(barcode: String) {
        viewModelScope.launch {
            val product = productRepository.getProductByBarcode(barcode)
            if (product == null) {
                _uiState.update { it.copy(errorMessage = "لم يتم العثور على منتج بالباركود: $barcode") }
            } else {
                addProductToCart(product)
            }
        }
    }

    fun addProductToCart(product: ProductEntity, quantity: Long = QuantityUtils.SCALE) {
        _uiState.update { state ->
            val list = state.items.toMutableList()
            val idx = list.indexOfFirst { it.product.id == product.id }
            if (idx >= 0) {
                val existing = list[idx]
                list[idx] = existing.copy(quantity = existing.quantity + quantity)
            } else {
                list += PurchaseCartItem(product = product, quantity = quantity, unitPrice = product.buyPrice)
            }
            state.copy(items = list, errorMessage = null)
        }
    }

    fun updateItem(index: Int, quantity: Long, unitPrice: Long) {
        _uiState.update { state ->
            if (index !in state.items.indices) return@update state
            val list = state.items.toMutableList()
            if (quantity <= 0L) {
                list.removeAt(index)
            } else {
                list[index] = list[index].copy(quantity = quantity, unitPrice = unitPrice.coerceAtLeast(0L))
            }
            state.copy(items = list)
        }
    }

    fun removeItem(index: Int) {
        _uiState.update { state ->
            val list = state.items.toMutableList()
            if (index in list.indices) list.removeAt(index)
            state.copy(items = list)
        }
    }

    fun selectSupplier(supplier: SupplierEntity) {
        _uiState.update { it.copy(selectedSupplier = supplier) }
    }

    fun setSupplierInvoiceRef(ref: String) {
        _uiState.update { it.copy(supplierInvoiceRef = ref) }
    }

    fun setDiscount(amount: Long) {
        _uiState.update { it.copy(discountAmount = amount.coerceAtLeast(0L)) }
    }

    fun setShippingCost(amount: Long) {
        _uiState.update { it.copy(shippingCost = amount.coerceAtLeast(0L)) }
    }

    fun setPaymentType(type: PaymentType) {
        _uiState.update { state ->
            val paid = when (type) {
                PaymentType.CASH, PaymentType.BANK_TRANSFER -> state.totalAmount
                PaymentType.CREDIT -> 0L
                PaymentType.PARTIAL -> state.paidAmount.coerceIn(0L, state.totalAmount)
            }
            state.copy(paymentType = type, paidAmount = paid)
        }
    }

    fun setPaidAmount(amount: Long) {
        _uiState.update { it.copy(paidAmount = amount.coerceAtLeast(0L)) }
    }

    fun selectCashAccount(accountId: Long) {
        _uiState.update { it.copy(cashAccountId = accountId) }
    }

    fun setDueDate(dueDate: Long?) {
        _uiState.update { it.copy(dueDate = dueDate) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun submitPurchase(allowNegativeCash: Boolean = false) {
        val state = _uiState.value
        val supplier = state.selectedSupplier
        if (supplier == null) {
            _uiState.update { it.copy(errorMessage = "اختر المورد أولاً") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val draft = PurchaseDraft(
                supplierId = supplier.id,
                supplierInvoiceRef = state.supplierInvoiceRef,
                items = state.items,
                discountAmount = state.discountAmount,
                shippingCost = state.shippingCost,
                paymentType = state.paymentType,
                paidAmount = state.effectivePaid,
                cashAccountId = state.cashAccountId,
                dueDate = state.dueDate,
                notes = state.notes,
                allowNegativeCash = allowNegativeCash
            )
            when (val res = createPurchaseUseCase(draft)) {
                is AppResult.Success -> _uiState.update { it.copy(isSaving = false, savedInvoiceId = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isSaving = false, errorMessage = res.message) }
            }
        }
    }

    fun startNewInvoice() {
        resetDefaults()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
