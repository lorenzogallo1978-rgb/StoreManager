package com.mystore.manager.domain.repository

import androidx.paging.PagingSource
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

interface CustomerRepository {
    fun getCustomersPaged(query: String?): PagingSource<Int, CustomerEntity>
    fun getAllCustomers(): Flow<List<CustomerEntity>>
    suspend fun searchCustomers(query: String, limit: Int = 30): List<CustomerEntity>
    fun getDebtors(): Flow<List<CustomerEntity>>
    fun getTotalDebtsToCollect(): Flow<Long?>
    fun getDebtorsCount(): Flow<Int>
    suspend fun getCustomerById(id: Long): CustomerEntity?
    fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?>
    suspend fun saveCustomer(customer: CustomerEntity): AppResult<Long>
    suspend fun deleteCustomer(id: Long): AppResult<Unit>
    fun getCustomerPayments(customerId: Long): Flow<List<PaymentEntity>>
}
