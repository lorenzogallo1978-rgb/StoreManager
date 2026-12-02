package com.mystore.manager.domain.repository

import androidx.paging.PagingSource
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.CategoryEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import kotlinx.coroutines.flow.Flow

interface ProductRepository {
    fun getProductsPaged(query: String?, categoryId: Long?): PagingSource<Int, ProductEntity>
    fun getAllProducts(): Flow<List<ProductEntity>>
    suspend fun searchProducts(query: String, limit: Int = 30): List<ProductEntity>
    suspend fun getProductById(id: Long): ProductEntity?
    fun getProductByIdFlow(id: Long): Flow<ProductEntity?>
    suspend fun getProductByBarcode(barcode: String): ProductEntity?
    fun getLowStockProducts(): Flow<List<ProductEntity>>
    fun getLowStockCount(): Flow<Int>
    fun getTotalProductsCount(): Flow<Int>
    fun getTotalInventoryCostValue(): Flow<Long?>
    fun getTotalInventorySellValue(): Flow<Long?>

    suspend fun saveProduct(product: ProductEntity): AppResult<Long>
    suspend fun deleteProduct(id: Long): AppResult<Unit>
    suspend fun adjustStock(productId: Long, newQuantity: Long, reason: String): AppResult<Unit>

    fun getAllCategories(): Flow<List<CategoryEntity>>
    suspend fun saveCategory(category: CategoryEntity): AppResult<Long>
    suspend fun deleteCategory(id: Long): AppResult<Unit>

    fun getStockMovementsPaged(productId: Long): PagingSource<Int, StockMovementEntity>
    fun getRecentStockMovements(productId: Long, limit: Int = 50): Flow<List<StockMovementEntity>>
}
