package com.mystore.manager.domain.usecase

import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentStatus
import javax.inject.Inject

/**
 * إلغاء دفعة مسجّلة بأمان (Soft Delete):
 * يعكس أثرها على الصندوق ورصيد العميل/المورد والفاتورة المرتبطة إن وُجدت،
 * ويسجّل ذلك في سجل التدقيق.
 */
class DeletePaymentUseCase @Inject constructor(
    private val db: AppDatabase
) {
    private val paymentDao = db.paymentDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val cashDao = db.cashDao()
    private val auditDao = db.auditDao()

    suspend operator fun invoke(paymentId: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val payment = paymentDao.getPaymentById(paymentId)
                    ?: throw IllegalArgumentException("الدفعة غير موجودة")
                if (payment.isDeleted) return@withTransaction

                val account = cashDao.getAccountById(payment.cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                val now = System.currentTimeMillis()
                paymentDao.softDeletePayment(paymentId)

                when (payment.partyType) {
                    PartyType.CUSTOMER -> {
                        customerDao.updateBalance(payment.partyId, payment.amount, now)
                        cashDao.updateBalance(account.id, -payment.amount, now)
                        cashDao.insertTransaction(
                            CashTransactionEntity(
                                cashAccountId = account.id,
                                type = CashTransactionType.OUT,
                                source = CashSource.ADJUSTMENT,
                                refId = payment.id,
                                amount = payment.amount,
                                date = now,
                                balanceAfter = account.balance - payment.amount,
                                notes = "إلغاء دفعة عميل ${payment.paymentNumber}"
                            )
                        )
                        if (payment.invoiceId != null && payment.invoiceType == InvoiceType.SALE) {
                            val inv = saleDao.getInvoiceById(payment.invoiceId)
                            if (inv != null && !inv.isDeleted) {
                                val newPaid = (inv.paidAmount - payment.amount).coerceAtLeast(0L)
                                val newStatus = if (newPaid == 0L) PaymentStatus.UNPAID else PaymentStatus.PARTIALLY_PAID
                                saleDao.applyPayment(inv.id, -payment.amount, newStatus, now)
                            }
                        }
                    }
                    PartyType.SUPPLIER -> {
                        supplierDao.updateBalance(payment.partyId, payment.amount, now)
                        cashDao.updateBalance(account.id, payment.amount, now)
                        cashDao.insertTransaction(
                            CashTransactionEntity(
                                cashAccountId = account.id,
                                type = CashTransactionType.IN,
                                source = CashSource.ADJUSTMENT,
                                refId = payment.id,
                                amount = payment.amount,
                                date = now,
                                balanceAfter = account.balance + payment.amount,
                                notes = "إلغاء دفعة مورد ${payment.paymentNumber}"
                            )
                        )
                        if (payment.invoiceId != null && payment.invoiceType == InvoiceType.PURCHASE) {
                            val inv = purchaseDao.getInvoiceById(payment.invoiceId)
                            if (inv != null && !inv.isDeleted) {
                                val newPaid = (inv.paidAmount - payment.amount).coerceAtLeast(0L)
                                val newStatus = if (newPaid == 0L) PaymentStatus.UNPAID else PaymentStatus.PARTIALLY_PAID
                                purchaseDao.applyPayment(inv.id, -payment.amount, newStatus, now)
                            }
                        }
                    }
                }

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "إلغاء دفعة",
                        entityName = "الدفعات",
                        entityId = payment.id,
                        details = "إلغاء الدفعة ${payment.paymentNumber} بقيمة ${MoneyUtils.format(payment.amount)}",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل إلغاء الدفعة", e)
        }
    }
}
