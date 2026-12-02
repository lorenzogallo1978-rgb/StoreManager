package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.IncomeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeDao {

    @Query(
        """
        SELECT * FROM incomes
        WHERE isDeleted = 0
        AND (:startDate IS NULL OR date >= :startDate)
        AND (:endDate IS NULL OR date <= :endDate)
        ORDER BY date DESC, id DESC
        """
    )
    fun getIncomesPaged(startDate: Long?, endDate: Long?): PagingSource<Int, IncomeEntity>

    @Query("SELECT * FROM incomes WHERE id = :id LIMIT 1")
    suspend fun getIncomeById(id: Long): IncomeEntity?

    @Query("SELECT * FROM incomes WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0 ORDER BY date DESC")
    fun getIncomesBetween(startDate: Long, endDate: Long): Flow<List<IncomeEntity>>

    @Query("SELECT SUM(amount) FROM incomes WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun getTotalIncomeBetween(startDate: Long, endDate: Long): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertIncome(income: IncomeEntity): Long

    @Update
    suspend fun updateIncome(income: IncomeEntity)

    @Query("UPDATE incomes SET isDeleted = 1 WHERE id = :id")
    suspend fun softDeleteIncome(id: Long)
}
