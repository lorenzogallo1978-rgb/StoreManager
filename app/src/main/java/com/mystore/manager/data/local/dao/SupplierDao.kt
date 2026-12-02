package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.SupplierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierDao {

    @Query(
        """
        SELECT * FROM suppliers
        WHERE isDeleted = 0
        AND (:query IS NULL OR name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun getSuppliersPaged(query: String?): PagingSource<Int, SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE currentBalance > 0 AND isDeleted = 0 ORDER BY currentBalance DESC")
    fun getCreditors(): Flow<List<SupplierEntity>>

    @Query("SELECT SUM(currentBalance) FROM suppliers WHERE currentBalance > 0 AND isDeleted = 0")
    fun getTotalDebtsToPay(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM suppliers WHERE currentBalance > 0 AND isDeleted = 0")
    fun getCreditorsCount(): Flow<Int>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getSupplierById(id: Long): SupplierEntity?

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    fun getSupplierByIdFlow(id: Long): Flow<SupplierEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplier(supplier: SupplierEntity): Long

    @Update
    suspend fun updateSupplier(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET currentBalance = currentBalance + :balanceDiff, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateBalance(id: Long, balanceDiff: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE suppliers SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteSupplier(id: Long, timestamp: Long = System.currentTimeMillis())
}
