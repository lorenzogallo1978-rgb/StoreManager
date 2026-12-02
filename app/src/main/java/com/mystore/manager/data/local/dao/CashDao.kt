package com.mystore.manager.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CashTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CashDao {

    @Query("SELECT * FROM cash_accounts WHERE isDeleted = 0 ORDER BY isDefault DESC, id ASC")
    fun getAllAccounts(): Flow<List<CashAccountEntity>>

    @Query("SELECT * FROM cash_accounts WHERE isDeleted = 0 ORDER BY isDefault DESC, id ASC")
    suspend fun getAllAccountsSync(): List<CashAccountEntity>

    @Query("SELECT * FROM cash_accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: Long): CashAccountEntity?

    @Query("SELECT * FROM cash_accounts WHERE isDefault = 1 AND isDeleted = 0 LIMIT 1")
    suspend fun getDefaultAccount(): CashAccountEntity?

    @Query("SELECT SUM(balance) FROM cash_accounts WHERE isDeleted = 0")
    fun getTotalCashBalance(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: CashAccountEntity): Long

    @Update
    suspend fun updateAccount(account: CashAccountEntity)

    @Query("UPDATE cash_accounts SET balance = balance + :amountDiff, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateBalance(id: Long, amountDiff: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE cash_accounts SET isDefault = 0")
    suspend fun clearDefaultFlag()

    @Query("UPDATE cash_accounts SET isDefault = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun setDefaultFlag(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE cash_accounts SET isDeleted = 1, isDefault = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteAccount(id: Long, timestamp: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: CashTransactionEntity): Long

    @Query("SELECT * FROM cash_transactions WHERE cashAccountId = :accountId ORDER BY date DESC, id DESC")
    fun getTransactionsPaged(accountId: Long): PagingSource<Int, CashTransactionEntity>

    @Query("SELECT * FROM cash_transactions ORDER BY date DESC, id DESC")
    fun getAllTransactionsPaged(): PagingSource<Int, CashTransactionEntity>

    @Query("SELECT * FROM cash_transactions WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC, id ASC")
    fun getTransactionsBetween(startDate: Long, endDate: Long): Flow<List<CashTransactionEntity>>

    @Query(
        """
        SELECT * FROM cash_transactions
        WHERE cashAccountId = :accountId AND date >= :startDate AND date <= :endDate
        ORDER BY date ASC, id ASC
        """
    )
    fun getTransactionsBetweenForAccount(accountId: Long, startDate: Long, endDate: Long): Flow<List<CashTransactionEntity>>

    @Query(
        """
        SELECT SUM(amount) FROM cash_transactions
        WHERE type IN ('IN', 'TRANSFER_IN') AND date >= :startDate AND date <= :endDate
        AND (:accountId IS NULL OR cashAccountId = :accountId)
        """
    )
    fun getTotalInBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?>

    @Query(
        """
        SELECT SUM(amount) FROM cash_transactions
        WHERE type IN ('OUT', 'TRANSFER_OUT') AND date >= :startDate AND date <= :endDate
        AND (:accountId IS NULL OR cashAccountId = :accountId)
        """
    )
    fun getTotalOutBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?>

    @Query(
        """
        SELECT * FROM cash_transactions
        WHERE cashAccountId = :accountId AND date < :beforeDate
        ORDER BY date DESC, id DESC LIMIT 1
        """
    )
    suspend fun getLastTransactionBefore(accountId: Long, beforeDate: Long): CashTransactionEntity?
}
