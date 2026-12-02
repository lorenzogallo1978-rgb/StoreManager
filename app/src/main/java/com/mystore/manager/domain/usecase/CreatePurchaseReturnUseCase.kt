package com.mystore.manager.domain.usecase

import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DocumentNumberGenerator
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.ReturnInvoiceEntity
import com.mystore.manager.data.local.entity.ReturnItemEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.StockMovementType
import com.mystore.manager.domain.model.ReturnItemInput
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * مرتجع مشتريات لمورد:
 * - يتحقق من وجود كمية كافية في المخزون لإعادتها للمورد.
 * - يخصم الكمية من المخزون.
 * - يخصم قيمة المرتجع من ديننا للمورد أولاً، وإن زاد يسترد نقداً إلى الصندوق.
 */
class CreatePurchaseReturnUseCase @Inject constructor(
    private val db: AppDatabase,
    private val numberGenerator: DocumentNumberGenerator
) {
    private val purchaseDao = db.purchaseDao()
    private val productDao = db.productDao()
    private val supplierDao = db.supplierDao()
    private val cashDao = db.cashDao()
    private val returnDao = db.returnDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    suspend operator fun invoke(
        purchaseInvoiceId: Long,
        itemsToReturn: List<ReturnItemInput>,
        cashAccountId: Long,
        notes: String = ""
    ): AppResult<Long> {
        val validInputs = itemsToReturn.filter { it.quantity > 0L }
        if (validInputs.isEmpty()) {
            return AppResult.Error("حدد كمية واحدة على الأقل للإرجاع")
        }

        return try {
            val returnId = db.withTransaction {
                val invoice = purchaseDao.getInvoiceById(purchaseInvoiceId)
                    ?: throw IllegalArgumentException("فاتورة الشراء الأصلية غير موجودة")
                if (invoice.isDeleted) throw IllegalStateException("لا يمكن إرجاع فاتورة محذوفة")

                val supplier = supplierDao.getSupplierById(invoice.supplierId)
                    ?: throw IllegalArgumentException("المورد غير موجود")
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                val origItems = purchaseDao.getInvoiceItemsSync(purchaseInvoiceId).associateBy { it.id }

                var totalReturnAmount = 0L
                val pendingReturnItems = mutableListOf<ReturnItemEntity>()

                for (input in validInputs) {
                    val origItem = origItems[input.originalItemId]
                        ?: throw IllegalArgumentException("أحد الأصناف لا ينتمي لهذه الفاتورة")
                    val returnable = origItem.quantity - origItem.returnedQuantity
                    if (input.quantity > returnable) {
                        throw IllegalStateException("الكمية المرتجعة لـ (${origItem.productName}) تتجاوز المتاح للإرجاع")
                    }

                    val product = productDao.getProductById(origItem.productId)
                        ?: throw IllegalArgumentException("المنتج غير موجود")
                    if (product.stockQuantity < input.quantity) {
                        throw IllegalStateException(
                            "الرصيد الحالي في المخزون لـ (${product.name}) لا يكفي لإرجاعه للمورد"
                        )
                    }

                    val lineTotal = ((origItem.totalAmount.toDouble() / origItem.quantity.toDouble()) * input.quantity).roundToLong()
                    totalReturnAmount += lineTotal

                    pendingReturnItems += ReturnItemEntity(
                        returnInvoiceId = 0L,
                        originalItemId = origItem.id,
                        productId = origItem.productId,
                        productName = origItem.productName,
                        quantity = input.quantity,
                        unitPrice = origItem.unitPrice,
                        costPrice = origItem.unitPrice,
                        totalAmount = lineTotal
                    )
                }

                val debtReduction = min(totalReturnAmount, invoice.remainingAmount)
                val cashRefund = totalReturnAmount - debtReduction

                val now = System.currentTimeMillis()
                val returnNumber = numberGenerator.nextReturnNumber()
                val newReturnId = returnDao.insertReturn(
                    ReturnInvoiceEntity(
                        returnNumber = returnNumber,
                        originalInvoiceId = invoice.id,
                        invoiceType = InvoiceType.PURCHASE,
                        partyId = supplier.id,
                        date = now,
                        totalAmount = totalReturnAmount,
                        totalCost = totalReturnAmount,
                        refundAmount = cashRefund,
                        debtAdjustment = debtReduction,
                        cashAccountId = account.id,
                        notes = notes.trim(),
                        createdAt = now
                    )
                )

                returnDao.insertReturnItems(pendingReturnItems.map { it.copy(returnInvoiceId = newReturnId) })

                for (rItem in pendingReturnItems) {
                    purchaseDao.addReturnedQuantity(rItem.originalItemId, rItem.quantity)
                    val product = productDao.getProductById(rItem.productId)!!
                    val newStock = product.stockQuantity - rItem.quantity
                    productDao.updateStock(rItem.productId, -rItem.quantity, now)
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = rItem.productId,
                            type = StockMovementType.RETURN_PURCHASE,
                            quantity = -rItem.quantity,
                            costPrice = rItem.unitPrice,
                            refId = newReturnId,
                            date = now,
                            balanceAfter = newStock,
                            notes = "مرتجع شراء $returnNumber (فاتورة ${invoice.invoiceNumber})"
                        )
                    )
                }

                if (debtReduction > 0L) {
                    val newRemaining = invoice.remainingAmount - debtReduction
                    val newStatus = when {
                        newRemaining == 0L -> PaymentStatus.PAID
                        invoice.paidAmount == 0L -> PaymentStatus.UNPAID
                        else -> PaymentStatus.PARTIALLY_PAID
                    }
                    purchaseDao.updateInvoice(
                        invoice.copy(
                            remainingAmount = newRemaining,
                            paymentStatus = newStatus,
                            updatedAt = now
                        )
                    )
                    supplierDao.updateBalance(supplier.id, -debtReduction, now)
                }

                if (cashRefund > 0L) {
                    cashDao.updateBalance(account.id, cashRefund, now)
                    cashDao.insertTransaction(
                        CashTransactionEntity(
                            cashAccountId = account.id,
                            type = CashTransactionType.IN,
                            source = CashSource.RETURN_PURCHASE,
                            refId = newReturnId,
                            amount = cashRefund,
                            date = now,
                            balanceAfter = account.balance + cashRefund,
                            notes = "استرداد نقدي لمرتجع مشتريات $returnNumber"
                        )
                    )
                }

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "مرتجع مشتريات",
                        entityName = "المرتجعات",
                        entityId = newReturnId,
                        details = "مرتجع $returnNumber لفاتورة ${invoice.invoiceNumber} بقيمة ${MoneyUtils.format(totalReturnAmount)}",
                        timestamp = now
                    )
                )

                newReturnId
            }
            AppResult.Success(returnId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل مرتجع المشتريات", e)
        }
    }
}
