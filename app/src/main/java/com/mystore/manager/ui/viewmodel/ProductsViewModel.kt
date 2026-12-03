package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.CategoryEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.domain.repository.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProductsUiMessage(
    val message: String? = null,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val productRepository: ProductRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    private val _uiMessage = MutableStateFlow(ProductsUiMessage())
    val uiMessage: StateFlow<ProductsUiMessage> = _uiMessage.asStateFlow()

    private val _selectedProduct = MutableStateFlow<ProductEntity?>(null)
    val selectedProduct: StateFlow<ProductEntity?> = _selectedProduct.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> = productRepository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> = productRepository.getLowStockProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalInventoryCost: StateFlow<Long> = productRepository.getTotalInventoryCostValue()
        .combine(MutableStateFlow(0L)) { value, _ -> value ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val productsPaged: Flow<PagingData<ProductEntity>> =
        combine(_searchQuery, _selectedCategoryId) { query, catId -> query to catId }
            .flatMapLatest { (query, catId) ->
                Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) {
                    productRepository.getProductsPaged(query, catId)
                }.flow
            }
            .cachedIn(viewModelScope)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
    }

    fun loadProduct(productId: Long) {
        viewModelScope.launch {
            _selectedProduct.value = if (productId > 0L) {
                productRepository.getProductById(productId)
            } else {
                null
            }
        }
    }

    suspend fun findByBarcode(barcode: String): ProductEntity? =
        productRepository.getProductByBarcode(barcode)

    fun stockMovementsPaged(productId: Long): Flow<PagingData<StockMovementEntity>> =
        Pager(PagingConfig(pageSize = 25, enablePlaceholders = false)) {
            productRepository.getStockMovementsPaged(productId)
        }.flow.cachedIn(viewModelScope)

    fun saveProduct(product: ProductEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            when (val res = productRepository.saveProduct(product)) {
                is AppResult.Success -> {
                    _uiMessage.value = ProductsUiMessage("تم حفظ المنتج بنجاح", false)
                    onSaved(res.data)
                }
                is AppResult.Error -> {
                    _uiMessage.value = ProductsUiMessage(res.message, true)
                }
            }
        }
    }

    fun deleteProduct(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = productRepository.deleteProduct(id)) {
                is AppResult.Success -> {
                    _uiMessage.value = ProductsUiMessage("تم حذف المنتج", false)
                    onDeleted()
                }
                is AppResult.Error -> {
                    _uiMessage.value = ProductsUiMessage(res.message, true)
                }
            }
        }
    }

    fun adjustStock(productId: Long, newQuantity: Long, reason: String) {
        viewModelScope.launch {
            when (val res = productRepository.adjustStock(productId, newQuantity, reason)) {
                is AppResult.Success -> {
                    loadProduct(productId)
                    _uiMessage.value = ProductsUiMessage("تمت تسوية المخزون بنجاح", false)
                }
                is AppResult.Error -> {
                    _uiMessage.value = ProductsUiMessage(res.message, true)
                }
            }
        }
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            when (val res = productRepository.saveCategory(category)) {
                is AppResult.Success -> _uiMessage.value = ProductsUiMessage("تم حفظ التصنيف", false)
                is AppResult.Error -> _uiMessage.value = ProductsUiMessage(res.message, true)
            }
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            when (val res = productRepository.deleteCategory(id)) {
                is AppResult.Success -> _uiMessage.value = ProductsUiMessage("تم حذف التصنيف", false)
                is AppResult.Error -> _uiMessage.value = ProductsUiMessage(res.message, true)
            }
        }
    }

    fun clearMessage() {
        _uiMessage.update { ProductsUiMessage() }
    }
}
