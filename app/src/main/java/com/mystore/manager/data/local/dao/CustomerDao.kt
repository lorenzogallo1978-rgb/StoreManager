package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Query(
        """
        SELECT * FROM customers
        WHERE isDeleted = 0
        AND (:query IS NULL OR name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun getCustomersPaged(query: String?): PagingSource<Int, CustomerEntity>

    @Query("SELECT * FROM customers WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllCustomers(): Flow<List<CustomerEntity>>

    @Query(
        """
        SELECT * FROM customers
        WHERE isDeleted = 0
        AND (name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%')
        ORDER BY name ASC
        LIMIT :limit
        """
    )
    suspend fun searchCustomers(query: String, limit: Int = 30): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE currentBalance > 0 AND isDeleted = 0 ORDER BY currentBalance DESC")
    fun getDebtors(): Flow<List<CustomerEntity>>

    @Query("SELECT SUM(currentBalance) FROM customers WHERE currentBalance > 0 AND isDeleted = 0")
    fun getTotalDebtsToCollect(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM customers WHERE currentBalance > 0 AND isDeleted = 0")
    fun getDebtorsCount(): Flow<Int>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET currentBalance = currentBalance + :balanceDiff, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateBalance(id: Long, balanceDiff: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE customers SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteCustomer(id: Long, timestamp: Long = System.currentTimeMillis())
}
