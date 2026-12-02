package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    @Query(
        """
        SELECT * FROM products
        WHERE isDeleted = 0
        AND (:categoryId IS NULL OR categoryId = :categoryId)
        AND (:query IS NULL OR name LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun getProductsPaged(query: String?, categoryId: Long?): PagingSource<Int, ProductEntity>

    @Query("SELECT * FROM products WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isDeleted = 0 ORDER BY name ASC")
    suspend fun getAllProductsSync(): List<ProductEntity>

    @Query(
        """
        SELECT * FROM products
        WHERE isDeleted = 0
        AND (name LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%')
        ORDER BY name ASC
        LIMIT :limit
        """
    )
    suspend fun searchProducts(query: String, limit: Int = 30): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    fun getProductByIdFlow(id: Long): Flow<ProductEntity?>

    @Query("SELECT * FROM products WHERE id IN (:ids)")
    suspend fun getProductsByIds(ids: List<Long>): List<ProductEntity>

    @Query("SELECT * FROM products WHERE barcode = :barcode AND isDeleted = 0 LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Query("SELECT * FROM products WHERE stockQuantity <= minAlertQuantity AND isDeleted = 0 ORDER BY stockQuantity ASC")
    fun getLowStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE stockQuantity <= minAlertQuantity AND isDeleted = 0 ORDER BY stockQuantity ASC")
    suspend fun getLowStockProductsSync(): List<ProductEntity>

    @Query("SELECT COUNT(*) FROM products WHERE stockQuantity <= minAlertQuantity AND isDeleted = 0")
    fun getLowStockCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products WHERE isDeleted = 0")
    fun getTotalProductsCount(): Flow<Int>

    @Query("SELECT SUM((stockQuantity * buyPrice) / 1000) FROM products WHERE isDeleted = 0")
    fun getTotalInventoryCostValue(): Flow<Long?>

    @Query("SELECT SUM((stockQuantity * sellPrice) / 1000) FROM products WHERE isDeleted = 0")
    fun getTotalInventorySellValue(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET stockQuantity = stockQuantity + :quantityDiff, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateStock(id: Long, quantityDiff: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE products SET buyPrice = :newCostPrice, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateCostPrice(id: Long, newCostPrice: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE products SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteProduct(id: Long, timestamp: Long = System.currentTimeMillis())
}
