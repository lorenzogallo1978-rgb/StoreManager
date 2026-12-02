package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.PurchaseItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {

    @Query(
        """
        SELECT * FROM purchase_invoices
        WHERE isDeleted = 0
        AND (:supplierId IS NULL OR supplierId = :supplierId)
        AND (:status IS NULL OR paymentStatus = :status)
        AND (:startDate IS NULL OR date >= :startDate)
        AND (:endDate IS NULL OR date <= :endDate)
        AND (:query IS NULL OR invoiceNumber LIKE '%' || :query || '%')
        ORDER BY date DESC, id DESC
        """
    )
    fun getInvoicesPaged(
        supplierId: Long?,
        status: String?,
        startDate: Long?,
        endDate: Long?,
        query: String?
    ): PagingSource<Int, PurchaseInvoiceEntity>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: Long): PurchaseInvoiceEntity?

    @Query("SELECT * FROM purchase_invoices WHERE id = :id LIMIT 1")
    fun getInvoiceByIdFlow(id: Long): Flow<PurchaseInvoiceEntity?>

    @Query("SELECT * FROM purchase_invoices WHERE supplierId = :supplierId AND isDeleted = 0 ORDER BY date ASC, id ASC")
    fun getInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT * FROM purchase_invoices WHERE supplierId = :supplierId AND isDeleted = 0 ORDER BY date ASC, id ASC")
    suspend fun getInvoicesForSupplierSync(supplierId: Long): List<PurchaseInvoiceEntity>

    @Query(
        """
        SELECT * FROM purchase_invoices
        WHERE supplierId = :supplierId AND remainingAmount > 0 AND isDeleted = 0
        ORDER BY date ASC, id ASC
        """
    )
    suspend fun getUnpaidInvoicesForSupplier(supplierId: Long): List<PurchaseInvoiceEntity>

    @Query(
        """
        SELECT * FROM purchase_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL AND dueDate < :now AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    fun getOverdueInvoices(now: Long): Flow<List<PurchaseInvoiceEntity>>

    @Query(
        """
        SELECT * FROM purchase_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL AND dueDate < :now AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    suspend fun getOverdueInvoicesSync(now: Long): List<PurchaseInvoiceEntity>

    @Query(
        """
        SELECT * FROM purchase_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL
        AND dueDate >= :from AND dueDate <= :until AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    suspend fun getDueSoonInvoicesSync(from: Long, until: Long): List<PurchaseInvoiceEntity>

    @Query("SELECT * FROM purchase_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0 ORDER BY date DESC")
    fun getInvoicesBetween(startDate: Long, endDate: Long): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT SUM(remainingAmount) FROM purchase_invoices WHERE remainingAmount > 0 AND isDeleted = 0")
    fun getTotalRemaining(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: PurchaseInvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: PurchaseInvoiceEntity)

    @Query(
        """
        UPDATE purchase_invoices
        SET paidAmount = paidAmount + :amount,
            remainingAmount = remainingAmount - :amount,
            paymentStatus = :newStatus,
            updatedAt = :timestamp
        WHERE id = :id
        """
    )
    suspend fun applyPayment(id: Long, amount: Long, newStatus: PaymentStatus, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE purchase_invoices SET paymentStatus = :newStatus, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateStatus(id: Long, newStatus: PaymentStatus, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE purchase_invoices SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteInvoice(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM purchase_items WHERE purchaseInvoiceId = :invoiceId ORDER BY id ASC")
    fun getInvoiceItems(invoiceId: Long): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items WHERE purchaseInvoiceId = :invoiceId ORDER BY id ASC")
    suspend fun getInvoiceItemsSync(invoiceId: Long): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemById(itemId: Long): PurchaseItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoiceItems(items: List<PurchaseItemEntity>)

    @Query("UPDATE purchase_items SET returnedQuantity = returnedQuantity + :quantity WHERE id = :itemId")
    suspend fun addReturnedQuantity(itemId: Long, quantity: Long)
}
