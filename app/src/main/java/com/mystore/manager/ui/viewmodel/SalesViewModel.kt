package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.domain.model.CreditLimitExceededException
import com.mystore.manager.domain.model.SaleCartItem
import com.mystore.manager.domain.model.SaleDraft
import com.mystore.manager.domain.repository.CashRepository
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.ProductRepository
import com.mystore.manager.domain.usecase.CreateSaleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SalesUiState(
    val selectedCustomer: CustomerEntity? = null,
    val items: List<SaleCartItem> = emptyList(),
    val isWholesaleMode: Boolean = false,
    val isDiscountPercentage: Boolean = false,
    val discountValueInput: Long = 0L,
    val discountPercentage: Double = 0.0,
    val applyTax: Boolean = false,
    val taxRate: Double = 0.0,
    val paymentType: PaymentType = PaymentType.CASH,
    val paidAmount: Long = 0L,
    val cashAccountId: Long = DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID,
    val dueDate: Long? = null,
    val notes: String = "",
    val searchResults: List<ProductEntity> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val creditLimitWarning: String? = null,
    val savedInvoiceId: Long? = null
) {
    val subtotal: Long
        get() = items.sumOf { item ->
            val sub = QuantityUtils.lineTotal(item.unitPrice, item.quantity)
            (sub - item.discountAmount).coerceAtLeast(0L)
        }

    val invoiceDiscountAmount: Long
        get() = if (isDiscountPercentage) {
            MoneyUtils.percentageOf(subtotal, discountPercentage).coerceIn(0L, subtotal)
        } else {
            discountValueInput.coerceIn(0L, subtotal)
        }

    val taxAmount: Long
        get() {
            val taxable = (subtotal - invoiceDiscountAmount).coerceAtLeast(0L)
            return if (applyTax && taxRate > 0.0) MoneyUtils.percentageOf(taxable, taxRate) else 0L
        }

    val totalAmount: Long
        get() = (subtotal - invoiceDiscountAmount).coerceAtLeast(0L) + taxAmount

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
class SalesViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val customerRepository: CustomerRepository,
    private val cashRepository: CashRepository,
    private val settingsDataStore: SettingsDataStore,
    private val createSaleUseCase: CreateSaleUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalesUiState())
    val uiState: StateFlow<SalesUiState> = _uiState.asStateFlow()

    val customers: StateFlow<List<CustomerEntity>> = customerRepository.getAllCustomers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cashAccounts: StateFlow<List<CashAccountEntity>> = cashRepository.getAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        resetDefaults()
    }

    private fun resetDefaults() {
        viewModelScope.launch {
            val defaultCustomer = customerRepository.getCustomerById(DatabaseSeeder.CASH_CUSTOMER_ID)
            val defaultAccount = cashRepository.getDefaultAccount()
            val settings = settingsDataStore.current()
            _uiState.update {
                SalesUiState(
                    selectedCustomer = defaultCustomer,
                    cashAccountId = defaultAccount?.id ?: DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID,
                    applyTax = settings.isTaxEnabled,
                    taxRate = settings.taxRate
                )
            }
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

    fun addProductToCart(product: ProductEntity, quantityToAdd: Long = QuantityUtils.SCALE) {
        if (product.stockQuantity <= 0L) {
            _uiState.update { it.copy(errorMessage = "المنتج (${product.name}) غير متوفر في المخزون حالياً") }
            return
        }
        _uiState.update { state ->
            val price = if (state.isWholesaleMode && product.wholesalePrice > 0L) {
                product.wholesalePrice
            } else {
                product.sellPrice
            }
            val currentList = state.items.toMutableList()
            val existingIndex = currentList.indexOfFirst { it.product.id == product.id }
            if (existingIndex >= 0) {
                val existing = currentList[existingIndex]
                val newQty = existing.quantity + quantityToAdd
                if (newQty > product.stockQuantity) {
                    return@update state.copy(
                        errorMessage = "الكمية المطلوبة من (${product.name}) تتجاوز المخزون المتاح (${QuantityUtils.toDisplay(product.stockQuantity, product.unit.title)})"
                    )
                }
                currentList[existingIndex] = existing.copy(quantity = newQty)
            } else {
                if (quantityToAdd > product.stockQuantity) {
                    return@update state.copy(
                        errorMessage = "الكمية المتاحة من (${product.name}) هي ${QuantityUtils.toDisplay(product.stockQuantity, product.unit.title)} فقط"
                    )
                }
                currentList += SaleCartItem(product = product, quantity = quantityToAdd, unitPrice = price)
            }
            state.copy(items = currentList, errorMessage = null)
        }
    }

    fun updateItem(index: Int, quantity: Long, unitPrice: Long, discount: Long = 0L) {
        _uiState.update { state ->
            if (index !in state.items.indices) return@update state
            val list = state.items.toMutableList()
            val item = list[index]
            if (quantity <= 0L) {
                list.removeAt(index)
            } else {
                if (quantity > item.product.stockQuantity) {
                    return@update state.copy(
                        errorMessage = "المتاح في المخزون لـ (${item.product.name}) هو ${QuantityUtils.toDisplay(item.product.stockQuantity, item.product.unit.title)}"
                    )
                }
                list[index] = item.copy(
                    quantity = quantity,
                    unitPrice = unitPrice.coerceAtLeast(0L),
                    discountAmount = discount.coerceAtLeast(0L)
                )
            }
            state.copy(items = list, errorMessage = null)
        }
    }

    fun removeItem(index: Int) {
        _uiState.update { state ->
            val list = state.items.toMutableList()
            if (index in list.indices) list.removeAt(index)
            state.copy(items = list)
        }
    }

    fun selectCustomer(customer: CustomerEntity) {
        _uiState.update { it.copy(selectedCustomer = customer) }
    }

    fun toggleWholesaleMode(wholesale: Boolean) {
        _uiState.update { state ->
            val updated = state.items.map { item ->
                val newPrice = if (wholesale && item.product.wholesalePrice > 0L) {
                    item.product.wholesalePrice
                } else {
                    item.product.sellPrice
                }
                item.copy(unitPrice = newPrice)
            }
            state.copy(isWholesaleMode = wholesale, items = updated)
        }
    }

    fun setDiscount(isPercentage: Boolean, value: Double) {
        _uiState.update {
            if (isPercentage) {
                it.copy(isDiscountPercentage = true, discountPercentage = value.coerceIn(0.0, 100.0))
            } else {
                it.copy(isDiscountPercentage = false, discountValueInput = value.toLong().coerceAtLeast(0L))
            }
        }
    }

    fun setTaxEnabled(enabled: Boolean) {
        _uiState.update { it.copy(applyTax = enabled) }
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

    fun submitSale(ignoreCreditLimit: Boolean = false) {
        val state = _uiState.value
        val customerId = state.selectedCustomer?.id ?: DatabaseSeeder.CASH_CUSTOMER_ID
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, creditLimitWarning = null) }
            val draft = SaleDraft(
                customerId = customerId,
                items = state.items,
                invoiceDiscount = state.discountValueInput,
                isDiscountPercentage = state.isDiscountPercentage,
                discountPercentage = state.discountPercentage,
                applyTax = state.applyTax,
                taxRate = state.taxRate,
                paymentType = state.paymentType,
                paidAmount = state.effectivePaid,
                cashAccountId = state.cashAccountId,
                dueDate = state.dueDate,
                notes = state.notes,
                ignoreCreditLimit = ignoreCreditLimit
            )
            when (val res = createSaleUseCase(draft)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSaving = false, savedInvoiceId = res.data) }
                }
                is AppResult.Error -> {
                    if (res.cause is CreditLimitExceededException) {
                        _uiState.update { it.copy(isSaving = false, creditLimitWarning = res.message) }
                    } else {
                        _uiState.update { it.copy(isSaving = false, errorMessage = res.message) }
                    }
                }
            }
        }
    }

    fun startNewInvoice() {
        resetDefaults()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, creditLimitWarning = null) }
    }
}
