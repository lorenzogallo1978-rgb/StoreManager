package com.mystore.manager.domain.usecase

import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DocumentNumberGenerator
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.PaymentStatus
import javax.inject.Inject
import kotlin.math.min

/**
 * تسجيل دفعة سداد دين (من عميل أو لمورد):
 * - يمنع تسجيل دفعة أكبر من الدين المستحق.
 * - إذا حُددت فاتورة، يطبّق السداد عليها مباشرة.
 * - إذا كانت الدفعة على الحساب العام، يوزّعها تلقائياً على الفواتير غير المسددة (الأقدم أولاً).
 * - يحدّث رصيد الصندوق ورصيد العميل/المورد ويسجّل سجل التدقيق.
 */
class RecordPaymentUseCase @Inject constructor(
    private val db: AppDatabase,
    private val numberGenerator: DocumentNumberGenerator
) {
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val paymentDao = db.paymentDao()
    private val cashDao = db.cashDao()
    private val auditDao = db.auditDao()

    suspend fun collectFromCustomer(
        customerId: Long,
        amount: Long,
        cashAccountId: Long,
        invoiceId: Long? = null,
        date: Long = System.currentTimeMillis(),
        notes: String = ""
    ): AppResult<Long> {
        if (amount <= 0L) return AppResult.Error("مبلغ الدفعة يجب أن يكون أكبر من صفر")

        return try {
            val paymentId = db.withTransaction {
                val customer = customerDao.getCustomerById(customerId)
                    ?: throw IllegalArgumentException("العميل غير موجود")
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                if (customer.currentBalance <= 0L) {
                    throw IllegalStateException("لا توجد ديون مستحقة على العميل ${customer.name}")
                }
                if (amount > customer.currentBalance) {
                    throw IllegalStateException(
                        "المبلغ (${MoneyUtils.format(amount)}) أكبر من الدين الحالي على العميل (${MoneyUtils.format(customer.currentBalance)})"
                    )
                }

                if (invoiceId != null) {
                    val invoice = saleDao.getInvoiceById(invoiceId)
                        ?: throw IllegalArgumentException("الفاتورة غير موجودة")
                    if (invoice.customerId != customerId) {
                        throw IllegalArgumentException("الفاتورة لا تخص هذا العميل")
                    }
                    if (amount > invoice.remainingAmount) {
                        throw IllegalStateException(
                            "المبلغ أكبر من المتبقي على الفاتورة (${MoneyUtils.format(invoice.remainingAmount)})"
                        )
                    }
                    val newStatus = if (amount == invoice.remainingAmount) {
                        PaymentStatus.PAID
                    } else {
                        PaymentStatus.PARTIALLY_PAID
                    }
                    saleDao.applyPayment(invoiceId, amount, newStatus, date)
                } else {
                    // توزيع تلقائي على الفواتير غير المسددة (الأقدم أولاً)
                    var left = amount
                    val unpaid = saleDao.getUnpaidInvoicesForCustomer(customerId)
                    for (inv in unpaid) {
                        if (left <= 0L) break
                        val portion = min(left, inv.remainingAmount)
                        val newStatus = if (portion == inv.remainingAmount) {
                            PaymentStatus.PAID
                        } else {
                            PaymentStatus.PARTIALLY_PAID
                        }
                        saleDao.applyPayment(inv.id, portion, newStatus, date)
                        left -= portion
                    }
                }

                val paymentNumber = numberGenerator.nextPaymentNumber()
                val newId = paymentDao.insertPayment(
                    PaymentEntity(
                        paymentNumber = paymentNumber,
                        partyType = PartyType.CUSTOMER,
                        partyId = customerId,
                        invoiceId = invoiceId,
                        invoiceType = if (invoiceId != null) InvoiceType.SALE else InvoiceType.GENERAL,
                        amount = amount,
                        date = date,
                        cashAccountId = account.id,
                        notes = notes.trim(),
                        createdAt = date
                    )
                )

                customerDao.updateBalance(customerId, -amount, date)
                cashDao.updateBalance(account.id, amount, date)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = account.id,
                        type = CashTransactionType.IN,
                        source = CashSource.CUSTOMER_PAYMENT,
                        refId = newId,
                        amount = amount,
                        date = date,
                        balanceAfter = account.balance + amount,
                        notes = "قبض من ${customer.name} ($paymentNumber)"
                    )
                )

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "قبض دفعة",
                        entityName = "الدفعات",
                        entityId = newId,
                        details = "قبض ${MoneyUtils.format(amount)} من العميل ${customer.name} ($paymentNumber)",
                        timestamp = date
                    )
                )

                newId
            }
            AppResult.Success(paymentId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل الدفعة", e)
        }
    }

    suspend fun payToSupplier(
        supplierId: Long,
        amount: Long,
        cashAccountId: Long,
        invoiceId: Long? = null,
        date: Long = System.currentTimeMillis(),
        notes: String = ""
    ): AppResult<Long> {
        if (amount <= 0L) return AppResult.Error("مبلغ الدفعة يجب أن يكون أكبر من صفر")

        return try {
            val paymentId = db.withTransaction {
                val supplier = supplierDao.getSupplierById(supplierId)
                    ?: throw IllegalArgumentException("المورد غير موجود")
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                if (supplier.currentBalance <= 0L) {
                    throw IllegalStateException("لا توجد مستحقات علينا للمورد ${supplier.name}")
                }
                if (amount > supplier.currentBalance) {
                    throw IllegalStateException(
                        "المبلغ (${MoneyUtils.format(amount)}) أكبر من الدين المستحق للمورد (${MoneyUtils.format(supplier.currentBalance)})"
                    )
                }
                if (account.balance < amount) {
                    throw IllegalStateException(
                        "رصيد (${account.name}) هو ${MoneyUtils.format(account.balance)} ولا يكفي للسداد"
                    )
                }

                if (invoiceId != null) {
                    val invoice = purchaseDao.getInvoiceById(invoiceId)
                        ?: throw IllegalArgumentException("الفاتورة غير موجودة")
                    if (invoice.supplierId != supplierId) {
                        throw IllegalArgumentException("الفاتورة لا تخص هذا المورد")
                    }
                    if (amount > invoice.remainingAmount) {
                        throw IllegalStateException(
                            "المبلغ أكبر من المتبقي على الفاتورة (${MoneyUtils.format(invoice.remainingAmount)})"
                        )
                    }
                    val newStatus = if (amount == invoice.remainingAmount) {
                        PaymentStatus.PAID
                    } else {
                        PaymentStatus.PARTIALLY_PAID
                    }
                    purchaseDao.applyPayment(invoiceId, amount, newStatus, date)
                } else {
                    var left = amount
                    val unpaid = purchaseDao.getUnpaidInvoicesForSupplier(supplierId)
                    for (inv in unpaid) {
                        if (left <= 0L) break
                        val portion = min(left, inv.remainingAmount)
                        val newStatus = if (portion == inv.remainingAmount) {
                            PaymentStatus.PAID
                        } else {
                            PaymentStatus.PARTIALLY_PAID
                        }
                        purchaseDao.applyPayment(inv.id, portion, newStatus, date)
                        left -= portion
                    }
                }

                val paymentNumber = numberGenerator.nextPaymentNumber()
                val newId = paymentDao.insertPayment(
                    PaymentEntity(
                        paymentNumber = paymentNumber,
                        partyType = PartyType.SUPPLIER,
                        partyId = supplierId,
                        invoiceId = invoiceId,
                        invoiceType = if (invoiceId != null) InvoiceType.PURCHASE else InvoiceType.GENERAL,
                        amount = amount,
                        date = date,
                        cashAccountId = account.id,
                        notes = notes.trim(),
                        createdAt = date
                    )
                )

                supplierDao.updateBalance(supplierId, -amount, date)
                cashDao.updateBalance(account.id, -amount, date)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = account.id,
                        type = CashTransactionType.OUT,
                        source = CashSource.SUPPLIER_PAYMENT,
                        refId = newId,
                        amount = amount,
                        date = date,
                        balanceAfter = account.balance - amount,
                        notes = "سداد للمورد ${supplier.name} ($paymentNumber)"
                    )
                )

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "سداد دفعة",
                        entityName = "الدفعات",
                        entityId = newId,
                        details = "سداد ${MoneyUtils.format(amount)} للمورد ${supplier.name} ($paymentNumber)",
                        timestamp = date
                    )
                )

                newId
            }
            AppResult.Success(paymentId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل السداد", e)
        }
    }
}
