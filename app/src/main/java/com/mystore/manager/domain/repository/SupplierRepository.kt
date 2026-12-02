package com.mystore.manager.domain.repository

import androidx.paging.PagingSource
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import kotlinx.coroutines.flow.Flow

interface SupplierRepository {
    fun getSuppliersPaged(query: String?): PagingSource<Int, SupplierEntity>
    fun getAllSuppliers(): Flow<List<SupplierEntity>>
    fun getCreditors(): Flow<List<SupplierEntity>>
    fun getTotalDebtsToPay(): Flow<Long?>
    fun getCreditorsCount(): Flow<Int>
    suspend fun getSupplierById(id: Long): SupplierEntity?
    fun getSupplierByIdFlow(id: Long): Flow<SupplierEntity?>
    suspend fun saveSupplier(supplier: SupplierEntity): AppResult<Long>
    suspend fun deleteSupplier(id: Long): AppResult<Unit>
    fun getSupplierPayments(supplierId: Long): Flow<List<PaymentEntity>>
}
