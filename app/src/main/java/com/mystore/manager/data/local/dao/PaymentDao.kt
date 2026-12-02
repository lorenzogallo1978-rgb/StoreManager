package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Query(
        """
        SELECT * FROM payments
        WHERE isDeleted = 0
        AND (:partyType IS NULL OR partyType = :partyType)
        AND (:partyId IS NULL OR partyId = :partyId)
        ORDER BY date DESC, id DESC
        """
    )
    fun getPaymentsPaged(partyType: String?, partyId: Long?): PagingSource<Int, PaymentEntity>

    @Query(
        """
        SELECT * FROM payments
        WHERE partyId = :partyId AND partyType = :partyType AND isDeleted = 0
        ORDER BY date ASC, id ASC
        """
    )
    fun getPaymentsForParty(partyId: Long, partyType: PartyType): Flow<List<PaymentEntity>>

    @Query(
        """
        SELECT * FROM payments
        WHERE partyId = :partyId AND partyType = :partyType AND isDeleted = 0
        ORDER BY date ASC, id ASC
        """
    )
    suspend fun getPaymentsForPartySync(partyId: Long, partyType: PartyType): List<PaymentEntity>

    @Query(
        """
        SELECT * FROM payments
        WHERE invoiceId = :invoiceId AND invoiceType = :invoiceType AND isDeleted = 0
        ORDER BY date ASC, id ASC
        """
    )
    fun getPaymentsForInvoice(invoiceId: Long, invoiceType: InvoiceType): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0 ORDER BY date DESC")
    fun getPaymentsBetween(startDate: Long, endDate: Long): Flow<List<PaymentEntity>>

    @Query(
        """
        SELECT SUM(amount) FROM payments
        WHERE partyType = :partyType AND date >= :startDate AND date <= :endDate AND isDeleted = 0
        """
    )
    fun getTotalPaymentsBetween(partyType: PartyType, startDate: Long, endDate: Long): Flow<Long?>

    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: Long): PaymentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Query("UPDATE payments SET isDeleted = 1 WHERE id = :id")
    suspend fun softDeletePayment(id: Long)
}
