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
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.StockMovementType
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * إلغاء فاتورة بيع أو شراء (Soft Delete) وعكس أثرها على المخزون والصندوق والدين.
 * يمنع الحذف إن كان للفاتورة دفعات لاحقة أو مرتجعات لتفادي تضارب الأرصدة.
 */
class DeleteInvoiceUseCase @Inject constructor(
    private val db: AppDatabase
) {
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val cashDao = db.cashDao()
    private val paymentDao = db.paymentDao()
    private val returnDao = db.returnDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    suspend fun deleteSaleInvoice(invoiceId: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val invoice = saleDao.getInvoiceById(invoiceId)
                    ?: throw IllegalArgumentException("الفاتورة غير موجودة")
                if (invoice.isDeleted) return@withTransaction

                val linkedReturns = returnDao.getReturnsForInvoice(invoiceId, InvoiceType.SALE).first()
                if (linkedReturns.isNotEmpty()) {
                    throw IllegalStateException("لا يمكن حذف فاتورة مرتبطة بمرتجعات")
                }
                val linkedPayments = paymentDao.getPaymentsForInvoice(invoiceId, InvoiceType.SALE).first()
                if (linkedPayments.isNotEmpty()) {
                    throw IllegalStateException("لا يمكن حذف فاتورة عليها دفعات مسجّلة، ألغِ الدفعات أولاً")
                }

                val now = System.currentTimeMillis()
                val items = saleDao.getInvoiceItemsSync(invoiceId)
                for (item in items) {
                    val product = productDao.getProductById(item.productId) ?: continue
                    val newQty = product.stockQuantity + item.quantity
                    productDao.updateStock(item.productId, item.quantity, now)
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = item.productId,
                            type = StockMovementType.ADJUSTMENT_IN,
                            quantity = item.quantity,
                            costPrice = item.costPrice,
                            refId = invoiceId,
                            date = now,
                            balanceAfter = newQty,
                            notes = "إلغاء فاتورة بيع ${invoice.invoiceNumber}"
                        )
                    )
                }

                if (invoice.paidAmount > 0L) {
                    val account = cashDao.getAccountById(invoice.cashAccountId)
                    if (account != null) {
                        cashDao.updateBalance(account.id, -invoice.paidAmount, now)
                        cashDao.insertTransaction(
                            CashTransactionEntity(
                                cashAccountId = account.id,
                                type = CashTransactionType.OUT,
                                source = CashSource.ADJUSTMENT,
                                refId = invoiceId,
                                amount = invoice.paidAmount,
                                date = now,
                                balanceAfter = account.balance - invoice.paidAmount,
                                notes = "إلغاء فاتورة بيع ${invoice.invoiceNumber}"
                            )
                        )
                    }
                }

                if (invoice.remainingAmount > 0L) {
                    customerDao.updateBalance(invoice.customerId, -invoice.remainingAmount, now)
                }

                saleDao.softDeleteInvoice(invoiceId, now)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "إلغاء فاتورة بيع",
                        entityName = "المبيعات",
                        entityId = invoiceId,
                        details = "إلغاء الفاتورة ${invoice.invoiceNumber} بقيمة ${MoneyUtils.format(invoice.totalAmount)}",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل إلغاء الفاتورة", e)
        }
    }

    suspend fun deletePurchaseInvoice(invoiceId: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val invoice = purchaseDao.getInvoiceById(invoiceId)
                    ?: throw IllegalArgumentException("الفاتورة غير موجودة")
                if (invoice.isDeleted) return@withTransaction

                val linkedReturns = returnDao.getReturnsForInvoice(invoiceId, InvoiceType.PURCHASE).first()
                if (linkedReturns.isNotEmpty()) {
                    throw IllegalStateException("لا يمكن حذف فاتورة شراء مرتبطة بمرتجعات")
                }
                val linkedPayments = paymentDao.getPaymentsForInvoice(invoiceId, InvoiceType.PURCHASE).first()
                if (linkedPayments.isNotEmpty()) {
                    throw IllegalStateException("لا يمكن حذف فاتورة عليها دفعات مسجّلة، ألغِ الدفعات أولاً")
                }

                val now = System.currentTimeMillis()
                val items = purchaseDao.getInvoiceItemsSync(invoiceId)
                for (item in items) {
                    val product = productDao.getProductById(item.productId) ?: continue
                    if (product.stockQuantity < item.quantity) {
                        throw IllegalStateException("لا يمكن حذف الفاتورة لأن جزءاً من كمية (${product.name}) تم بيعه")
                    }
                    val newQty = product.stockQuantity - item.quantity
                    productDao.updateStock(item.productId, -item.quantity, now)
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = item.productId,
                            type = StockMovementType.ADJUSTMENT_OUT,
                            quantity = -item.quantity,
                            costPrice = item.unitPrice,
                            refId = invoiceId,
                            date = now,
                            balanceAfter = newQty,
                            notes = "إلغاء فاتورة شراء ${invoice.invoiceNumber}"
                        )
                    )
                }

                if (invoice.paidAmount > 0L) {
                    val account = cashDao.getAccountById(invoice.cashAccountId)
                    if (account != null) {
                        cashDao.updateBalance(account.id, invoice.paidAmount, now)
                        cashDao.insertTransaction(
                            CashTransactionEntity(
                                cashAccountId = account.id,
                                type = CashTransactionType.IN,
                                source = CashSource.ADJUSTMENT,
                                refId = invoiceId,
                                amount = invoice.paidAmount,
                                date = now,
                                balanceAfter = account.balance + invoice.paidAmount,
                                notes = "إلغاء فاتورة شراء ${invoice.invoiceNumber}"
                            )
                        )
                    }
                }

                if (invoice.remainingAmount > 0L) {
                    supplierDao.updateBalance(invoice.supplierId, -invoice.remainingAmount, now)
                }

                purchaseDao.softDeleteInvoice(invoiceId, now)
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "إلغاء فاتورة شراء",
                        entityName = "المشتريات",
                        entityId = invoiceId,
                        details = "إلغاء فاتورة شراء ${invoice.invoiceNumber} بقيمة ${MoneyUtils.format(invoice.totalAmount)}",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل إلغاء الفاتورة", e)
        }
    }
}
