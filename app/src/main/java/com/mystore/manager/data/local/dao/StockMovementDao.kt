package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mystore.manager.data.local.entity.StockMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StockMovementDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMovement(movement: StockMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMovements(movements: List<StockMovementEntity>)

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY date DESC, id DESC")
    fun getMovementsForProductPaged(productId: Long): PagingSource<Int, StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY date DESC, id DESC LIMIT :limit")
    fun getRecentMovementsForProduct(productId: Long, limit: Int = 50): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE date >= :startDate AND date <= :endDate ORDER BY date DESC, id DESC")
    fun getMovementsBetween(startDate: Long, endDate: Long): Flow<List<StockMovementEntity>>
}
