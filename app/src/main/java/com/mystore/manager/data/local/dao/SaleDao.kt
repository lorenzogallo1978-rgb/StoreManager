package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SaleItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {

    @Query(
        """
        SELECT * FROM sale_invoices
        WHERE isDeleted = 0
        AND (:customerId IS NULL OR customerId = :customerId)
        AND (:status IS NULL OR paymentStatus = :status)
        AND (:startDate IS NULL OR date >= :startDate)
        AND (:endDate IS NULL OR date <= :endDate)
        AND (:query IS NULL OR invoiceNumber LIKE '%' || :query || '%')
        ORDER BY date DESC, id DESC
        """
    )
    fun getInvoicesPaged(
        customerId: Long?,
        status: String?,
        startDate: Long?,
        endDate: Long?,
        query: String?
    ): PagingSource<Int, SaleInvoiceEntity>

    @Query("SELECT * FROM sale_invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: Long): SaleInvoiceEntity?

    @Query("SELECT * FROM sale_invoices WHERE id = :id LIMIT 1")
    fun getInvoiceByIdFlow(id: Long): Flow<SaleInvoiceEntity?>

    @Query("SELECT * FROM sale_invoices WHERE invoiceNumber = :number LIMIT 1")
    suspend fun getInvoiceByNumber(number: String): SaleInvoiceEntity?

    @Query("SELECT * FROM sale_invoices WHERE customerId = :customerId AND isDeleted = 0 ORDER BY date ASC, id ASC")
    fun getInvoicesForCustomer(customerId: Long): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices WHERE customerId = :customerId AND isDeleted = 0 ORDER BY date ASC, id ASC")
    suspend fun getInvoicesForCustomerSync(customerId: Long): List<SaleInvoiceEntity>

    @Query(
        """
        SELECT * FROM sale_invoices
        WHERE customerId = :customerId AND remainingAmount > 0 AND isDeleted = 0
        ORDER BY date ASC, id ASC
        """
    )
    suspend fun getUnpaidInvoicesForCustomer(customerId: Long): List<SaleInvoiceEntity>

    @Query(
        """
        SELECT * FROM sale_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL AND dueDate < :now AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    fun getOverdueInvoices(now: Long): Flow<List<SaleInvoiceEntity>>

    @Query(
        """
        SELECT * FROM sale_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL AND dueDate < :now AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    suspend fun getOverdueInvoicesSync(now: Long): List<SaleInvoiceEntity>

    @Query(
        """
        SELECT * FROM sale_invoices
        WHERE remainingAmount > 0 AND dueDate IS NOT NULL
        AND dueDate >= :from AND dueDate <= :until AND isDeleted = 0
        ORDER BY dueDate ASC
        """
    )
    suspend fun getDueSoonInvoicesSync(from: Long, until: Long): List<SaleInvoiceEntity>

    @Query("SELECT * FROM sale_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0 ORDER BY date DESC")
    fun getInvoicesBetween(startDate: Long, endDate: Long): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT COUNT(*) FROM sale_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun countInvoicesBetween(startDate: Long, endDate: Long): Flow<Int>

    @Query("SELECT SUM(remainingAmount) FROM sale_invoices WHERE remainingAmount > 0 AND isDeleted = 0")
    fun getTotalRemaining(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: SaleInvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: SaleInvoiceEntity)

    @Query(
        """
        UPDATE sale_invoices
        SET paidAmount = paidAmount + :amount,
            remainingAmount = remainingAmount - :amount,
            paymentStatus = :newStatus,
            updatedAt = :timestamp
        WHERE id = :id
        """
    )
    suspend fun applyPayment(id: Long, amount: Long, newStatus: PaymentStatus, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE sale_invoices SET paymentStatus = :newStatus, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateStatus(id: Long, newStatus: PaymentStatus, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE sale_invoices SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteInvoice(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM sale_items WHERE saleInvoiceId = :invoiceId ORDER BY id ASC")
    fun getInvoiceItems(invoiceId: Long): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE saleInvoiceId = :invoiceId ORDER BY id ASC")
    suspend fun getInvoiceItemsSync(invoiceId: Long): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemById(itemId: Long): SaleItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoiceItems(items: List<SaleItemEntity>)

    @Query("UPDATE sale_items SET returnedQuantity = returnedQuantity + :quantity WHERE id = :itemId")
    suspend fun addReturnedQuantity(itemId: Long, quantity: Long)
}
