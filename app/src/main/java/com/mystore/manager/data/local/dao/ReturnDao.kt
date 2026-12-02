package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.ReturnInvoiceEntity
import com.mystore.manager.data.local.entity.ReturnItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReturnDao {

    @Query("SELECT * FROM return_invoices WHERE invoiceType = :type AND isDeleted = 0 ORDER BY date DESC, id DESC")
    fun getReturnsPaged(type: InvoiceType): PagingSource<Int, ReturnInvoiceEntity>

    @Query("SELECT * FROM return_invoices WHERE id = :id LIMIT 1")
    suspend fun getReturnById(id: Long): ReturnInvoiceEntity?

    @Query(
        """
        SELECT * FROM return_invoices
        WHERE originalInvoiceId = :invoiceId AND invoiceType = :type AND isDeleted = 0
        ORDER BY date ASC
        """
    )
    fun getReturnsForInvoice(invoiceId: Long, type: InvoiceType): Flow<List<ReturnInvoiceEntity>>

    @Query(
        """
        SELECT * FROM return_invoices
        WHERE partyId = :partyId AND invoiceType = :type AND isDeleted = 0
        ORDER BY date ASC
        """
    )
    suspend fun getReturnsForPartySync(partyId: Long, type: InvoiceType): List<ReturnInvoiceEntity>

    @Query(
        """
        SELECT * FROM return_invoices
        WHERE invoiceType = :type AND date >= :startDate AND date <= :endDate AND isDeleted = 0
        ORDER BY date DESC
        """
    )
    fun getReturnsBetween(type: InvoiceType, startDate: Long, endDate: Long): Flow<List<ReturnInvoiceEntity>>

    @Query(
        """
        SELECT SUM(totalAmount) FROM return_invoices
        WHERE invoiceType = :type AND date >= :startDate AND date <= :endDate AND isDeleted = 0
        """
    )
    fun getTotalReturnsBetween(type: InvoiceType, startDate: Long, endDate: Long): Flow<Long?>

    @Query(
        """
        SELECT SUM(totalCost) FROM return_invoices
        WHERE invoiceType = :type AND date >= :startDate AND date <= :endDate AND isDeleted = 0
        """
    )
    fun getTotalReturnsCostBetween(type: InvoiceType, startDate: Long, endDate: Long): Flow<Long?>

    @Query("SELECT * FROM return_items WHERE returnInvoiceId = :returnId ORDER BY id ASC")
    fun getReturnItems(returnId: Long): Flow<List<ReturnItemEntity>>

    @Query("SELECT * FROM return_items WHERE returnInvoiceId = :returnId ORDER BY id ASC")
    suspend fun getReturnItemsSync(returnId: Long): List<ReturnItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturn(returnInvoice: ReturnInvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnItems(items: List<ReturnItemEntity>)
}
