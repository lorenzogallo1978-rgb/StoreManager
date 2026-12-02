package com.mystore.manager.data.repository

import androidx.paging.PagingSource
import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CategoryEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.StockMovementType
import com.mystore.manager.domain.repository.ProductRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProductRepositoryImpl @Inject constructor(
    private val db: AppDatabase
) : ProductRepository {

    private val productDao = db.productDao()
    private val categoryDao = db.categoryDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    override fun getProductsPaged(query: String?, categoryId: Long?): PagingSource<Int, ProductEntity> {
        val cleanQuery = query?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCategory = categoryId?.takeIf { it > 0L }
        return productDao.getProductsPaged(cleanQuery, cleanCategory)
    }

    override fun getAllProducts(): Flow<List<ProductEntity>> = productDao.getAllProducts()

    override suspend fun searchProducts(query: String, limit: Int): List<ProductEntity> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return productDao.searchProducts(clean, limit)
    }

    override suspend fun getProductById(id: Long): ProductEntity? = productDao.getProductById(id)

    override fun getProductByIdFlow(id: Long): Flow<ProductEntity?> = productDao.getProductByIdFlow(id)

    override suspend fun getProductByBarcode(barcode: String): ProductEntity? {
        val clean = barcode.trim()
        if (clean.isEmpty()) return null
        return productDao.getProductByBarcode(clean)
    }

    override fun getLowStockProducts(): Flow<List<ProductEntity>> = productDao.getLowStockProducts()

    override fun getLowStockCount(): Flow<Int> = productDao.getLowStockCount()

    override fun getTotalProductsCount(): Flow<Int> = productDao.getTotalProductsCount()

    override fun getTotalInventoryCostValue(): Flow<Long?> = productDao.getTotalInventoryCostValue()

    override fun getTotalInventorySellValue(): Flow<Long?> = productDao.getTotalInventorySellValue()

    override suspend fun saveProduct(product: ProductEntity): AppResult<Long> {
        val cleanName = product.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم المنتج مطلوب")
        if (product.sellPrice < 0L || product.buyPrice < 0L) {
            return AppResult.Error("السعر لا يمكن أن يكون سالباً")
        }

        val cleanBarcode = product.barcode?.trim()?.takeIf { it.isNotEmpty() }

        return try {
            val savedId = db.withTransaction {
                if (cleanBarcode != null) {
                    val existingByBarcode = productDao.getProductByBarcode(cleanBarcode)
                    if (existingByBarcode != null && existingByBarcode.id != product.id) {
                        throw IllegalArgumentException("الباركود مسجّل مسبقاً للمنتج: ${existingByBarcode.name}")
                    }
                }

                val now = System.currentTimeMillis()
                val normalized = product.copy(
                    name = cleanName,
                    barcode = cleanBarcode,
                    updatedAt = now
                )

                if (normalized.id == 0L) {
                    val newId = productDao.insertProduct(normalized.copy(createdAt = now))
                    if (normalized.stockQuantity > 0L) {
                        stockMovementDao.insertMovement(
                            StockMovementEntity(
                                productId = newId,
                                type = StockMovementType.INITIAL,
                                quantity = normalized.stockQuantity,
                                costPrice = normalized.buyPrice,
                                date = now,
                                balanceAfter = normalized.stockQuantity,
                                notes = "رصيد افتتاحي عند إضافة المنتج"
                            )
                        )
                    }
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "إضافة منتج",
                            entityName = "المنتجات",
                            entityId = newId,
                            details = "إضافة المنتج: $cleanName",
                            timestamp = now
                        )
                    )
                    newId
                } else {
                    val old = productDao.getProductById(normalized.id)
                        ?: throw IllegalArgumentException("المنتج غير موجود")
                    // تعديل الكمية يتم عبر adjustStock فقط حتى لا تضيع حركة المخزون
                    val toUpdate = normalized.copy(stockQuantity = old.stockQuantity)
                    productDao.updateProduct(toUpdate)
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "تعديل منتج",
                            entityName = "المنتجات",
                            entityId = normalized.id,
                            details = "تعديل بيانات المنتج: $cleanName",
                            timestamp = now
                        )
                    )
                    normalized.id
                }
            }
            AppResult.Success(savedId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ المنتج", e)
        }
    }

    override suspend fun deleteProduct(id: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val product = productDao.getProductById(id)
                    ?: throw IllegalArgumentException("المنتج غير موجود")
                productDao.softDeleteProduct(id)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "حذف منتج",
                        entityName = "المنتجات",
                        entityId = id,
                        details = "حذف المنتج: ${product.name}"
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف المنتج", e)
        }
    }

    override suspend fun adjustStock(productId: Long, newQuantity: Long, reason: String): AppResult<Unit> {
        if (newQuantity < 0L) return AppResult.Error("الكمية لا يمكن أن تكون سالبة")
        return try {
            db.withTransaction {
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("المنتج غير موجود")
                val diff = newQuantity - product.stockQuantity
                if (diff == 0L) return@withTransaction

                val now = System.currentTimeMillis()
                val moveType = if (diff > 0L) StockMovementType.ADJUSTMENT_IN else StockMovementType.ADJUSTMENT_OUT
                productDao.updateStock(productId, diff, now)

                stockMovementDao.insertMovement(
                    StockMovementEntity(
                        productId = productId,
                        type = moveType,
                        quantity = diff,
                        costPrice = product.buyPrice,
                        date = now,
                        balanceAfter = newQuantity,
                        notes = reason.trim().ifEmpty { "تسوية جرد يدوية" }
                    )
                )

                val oldDisplay = QuantityUtils.toDisplayNumberOnly(product.stockQuantity)
                val newDisplay = QuantityUtils.toDisplayNumberOnly(newQuantity)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "تسوية مخزون",
                        entityName = "المخزون",
                        entityId = productId,
                        details = "تعديل كمية ${product.name} من $oldDisplay إلى $newDisplay. السبب: $reason",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسوية المخزون", e)
        }
    }

    override fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    override suspend fun saveCategory(category: CategoryEntity): AppResult<Long> {
        val cleanName = category.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم التصنيف مطلوب")
        return try {
            val existing = categoryDao.getCategoryByName(cleanName)
            if (existing != null && existing.id != category.id) {
                return AppResult.Error("يوجد تصنيف بهذا الاسم بالفعل")
            }
            val now = System.currentTimeMillis()
            val id = if (category.id == 0L) {
                categoryDao.insertCategory(category.copy(name = cleanName, createdAt = now, updatedAt = now))
            } else {
                categoryDao.updateCategory(category.copy(name = cleanName, updatedAt = now))
                category.id
            }
            AppResult.Success(id)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ التصنيف", e)
        }
    }

    override suspend fun deleteCategory(id: Long): AppResult<Unit> {
        if (id == DatabaseSeeder.DEFAULT_CATEGORY_ID) {
            return AppResult.Error("لا يمكن حذف التصنيف الافتراضي (عام)")
        }
        return try {
            val count = categoryDao.countProductsInCategory(id)
            if (count > 0) {
                return AppResult.Error("لا يمكن حذف التصنيف لأن به $count منتجاً")
            }
            categoryDao.softDeleteCategory(id)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف التصنيف", e)
        }
    }

    override fun getStockMovementsPaged(productId: Long): PagingSource<Int, StockMovementEntity> =
        stockMovementDao.getMovementsForProductPaged(productId)

    override fun getRecentStockMovements(productId: Long, limit: Int): Flow<List<StockMovementEntity>> =
        stockMovementDao.getRecentMovementsForProduct(productId, limit)
}
