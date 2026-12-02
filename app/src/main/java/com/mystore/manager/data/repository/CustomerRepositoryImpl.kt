package com.mystore.manager.data.repository

import androidx.paging.PagingSource
import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.domain.repository.CustomerRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomerRepositoryImpl @Inject constructor(
    private val db: AppDatabase
) : CustomerRepository {

    private val customerDao = db.customerDao()
    private val paymentDao = db.paymentDao()
    private val auditDao = db.auditDao()

    override fun getCustomersPaged(query: String?): PagingSource<Int, CustomerEntity> {
        val clean = query?.trim()?.takeIf { it.isNotEmpty() }
        return customerDao.getCustomersPaged(clean)
    }

    override fun getAllCustomers(): Flow<List<CustomerEntity>> = customerDao.getAllCustomers()

    override suspend fun searchCustomers(query: String, limit: Int): List<CustomerEntity> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return customerDao.searchCustomers(clean, limit)
    }

    override fun getDebtors(): Flow<List<CustomerEntity>> = customerDao.getDebtors()

    override fun getTotalDebtsToCollect(): Flow<Long?> = customerDao.getTotalDebtsToCollect()

    override fun getDebtorsCount(): Flow<Int> = customerDao.getDebtorsCount()

    override suspend fun getCustomerById(id: Long): CustomerEntity? = customerDao.getCustomerById(id)

    override fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?> = customerDao.getCustomerByIdFlow(id)

    override suspend fun saveCustomer(customer: CustomerEntity): AppResult<Long> {
        val cleanName = customer.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم العميل مطلوب")
        if (customer.creditLimit < 0L) return AppResult.Error("الحد الائتماني لا يمكن أن يكون سالباً")

        return try {
            val savedId = db.withTransaction {
                val now = System.currentTimeMillis()
                val normalized = customer.copy(
                    name = cleanName,
                    phone = customer.phone.trim(),
                    address = customer.address.trim(),
                    notes = customer.notes.trim(),
                    updatedAt = now
                )
                if (normalized.id == 0L) {
                    val newId = customerDao.insertCustomer(normalized.copy(createdAt = now))
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "إضافة عميل",
                            entityName = "العملاء",
                            entityId = newId,
                            details = "إضافة العميل: $cleanName",
                            timestamp = now
                        )
                    )
                    newId
                } else {
                    val existing = customerDao.getCustomerById(normalized.id)
                        ?: throw IllegalArgumentException("العميل غير موجود")
                    // نحافظ على الرصيد الحالي ولا نسمح بتعديله من بطاقة العميل مباشرة
                    customerDao.updateCustomer(normalized.copy(currentBalance = existing.currentBalance))
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "تعديل عميل",
                            entityName = "العملاء",
                            entityId = normalized.id,
                            details = "تعديل بيانات العميل: $cleanName",
                            timestamp = now
                        )
                    )
                    normalized.id
                }
            }
            AppResult.Success(savedId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ العميل", e)
        }
    }

    override suspend fun deleteCustomer(id: Long): AppResult<Unit> {
        if (id == DatabaseSeeder.CASH_CUSTOMER_ID) {
            return AppResult.Error("لا يمكن حذف الزبون النقدي الافتراضي")
        }
        return try {
            db.withTransaction {
                val customer = customerDao.getCustomerById(id)
                    ?: throw IllegalArgumentException("العميل غير موجود")
                if (customer.currentBalance != 0L) {
                    throw IllegalStateException(
                        "لا يمكن حذف العميل لأن رصيده الحالي (${MoneyUtils.format(customer.currentBalance)}) غير مصفّر"
                    )
                }
                customerDao.softDeleteCustomer(id)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "حذف عميل",
                        entityName = "العملاء",
                        entityId = id,
                        details = "حذف العميل: ${customer.name}"
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف العميل", e)
        }
    }

    override fun getCustomerPayments(customerId: Long): Flow<List<PaymentEntity>> =
        paymentDao.getPaymentsForParty(customerId, PartyType.CUSTOMER)
}
