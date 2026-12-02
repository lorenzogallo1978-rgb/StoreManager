package com.mystore.manager.data.repository

import androidx.paging.PagingSource
import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.SupplierEntity
import com.mystore.manager.domain.repository.SupplierRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupplierRepositoryImpl @Inject constructor(
    private val db: AppDatabase
) : SupplierRepository {

    private val supplierDao = db.supplierDao()
    private val paymentDao = db.paymentDao()
    private val auditDao = db.auditDao()

    override fun getSuppliersPaged(query: String?): PagingSource<Int, SupplierEntity> {
        val clean = query?.trim()?.takeIf { it.isNotEmpty() }
        return supplierDao.getSuppliersPaged(clean)
    }

    override fun getAllSuppliers(): Flow<List<SupplierEntity>> = supplierDao.getAllSuppliers()

    override fun getCreditors(): Flow<List<SupplierEntity>> = supplierDao.getCreditors()

    override fun getTotalDebtsToPay(): Flow<Long?> = supplierDao.getTotalDebtsToPay()

    override fun getCreditorsCount(): Flow<Int> = supplierDao.getCreditorsCount()

    override suspend fun getSupplierById(id: Long): SupplierEntity? = supplierDao.getSupplierById(id)

    override fun getSupplierByIdFlow(id: Long): Flow<SupplierEntity?> = supplierDao.getSupplierByIdFlow(id)

    override suspend fun saveSupplier(supplier: SupplierEntity): AppResult<Long> {
        val cleanName = supplier.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم المورد مطلوب")

        return try {
            val savedId = db.withTransaction {
                val now = System.currentTimeMillis()
                val normalized = supplier.copy(
                    name = cleanName,
                    phone = supplier.phone.trim(),
                    address = supplier.address.trim(),
                    notes = supplier.notes.trim(),
                    updatedAt = now
                )
                if (normalized.id == 0L) {
                    val newId = supplierDao.insertSupplier(normalized.copy(createdAt = now))
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "إضافة مورد",
                            entityName = "الموردين",
                            entityId = newId,
                            details = "إضافة المورد: $cleanName",
                            timestamp = now
                        )
                    )
                    newId
                } else {
                    val existing = supplierDao.getSupplierById(normalized.id)
                        ?: throw IllegalArgumentException("المورد غير موجود")
                    supplierDao.updateSupplier(normalized.copy(currentBalance = existing.currentBalance))
                    auditDao.insertLog(
                        AuditLogEntity(
                            action = "تعديل مورد",
                            entityName = "الموردين",
                            entityId = normalized.id,
                            details = "تعديل بيانات المورد: $cleanName",
                            timestamp = now
                        )
                    )
                    normalized.id
                }
            }
            AppResult.Success(savedId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ المورد", e)
        }
    }

    override suspend fun deleteSupplier(id: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val supplier = supplierDao.getSupplierById(id)
                    ?: throw IllegalArgumentException("المورد غير موجود")
                if (supplier.currentBalance != 0L) {
                    throw IllegalStateException(
                        "لا يمكن حذف المورد لأن له مستحقات متبقية (${MoneyUtils.format(supplier.currentBalance)})"
                    )
                }
                supplierDao.softDeleteSupplier(id)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "حذف مورد",
                        entityName = "الموردين",
                        entityId = id,
                        details = "حذف المورد: ${supplier.name}"
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف المورد", e)
        }
    }

    override fun getSupplierPayments(supplierId: Long): Flow<List<PaymentEntity>> =
        paymentDao.getPaymentsForParty(supplierId, PartyType.SUPPLIER)
}
