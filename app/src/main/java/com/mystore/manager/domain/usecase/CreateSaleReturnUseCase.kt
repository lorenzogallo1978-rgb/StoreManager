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
 * مرتجع مبيعات (جزئي أو كلي):
 * - يتحقق أن الكمية المرتجعة لا تتجاوز المباعة مطروحاً منها المرتجعات السابقة.
 * - يعيد البضاعة إلى المخزون.
 * - يخصم قيمة المرتجع من دين العميل على الفاتورة أولاً، وإن تبقى مبلغ يعيده نقداً من الصندوق.
 */
class CreateSaleReturnUseCase @Inject constructor(
    private val db: AppDatabase,
    private val numberGenerator: DocumentNumberGenerator
) {
    private val saleDao = db.saleDao()
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val cashDao = db.cashDao()
    private val returnDao = db.returnDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    suspend operator fun invoke(
        saleInvoiceId: Long,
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
                val invoice = saleDao.getInvoiceById(saleInvoiceId)
                    ?: throw IllegalArgumentException("الفاتورة الأصلية غير موجودة")
                if (invoice.isDeleted) throw IllegalStateException("لا يمكن إرجاع فاتورة محذوفة")

                val customer = customerDao.getCustomerById(invoice.customerId)
                    ?: throw IllegalArgumentException("العميل غير موجود")
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                val origItems = saleDao.getInvoiceItemsSync(saleInvoiceId).associateBy { it.id }

                var totalReturnAmount = 0L
                var totalReturnCost = 0L
                val pendingReturnItems = mutableListOf<ReturnItemEntity>()

                for (input in validInputs) {
                    val origItem = origItems[input.originalItemId]
                        ?: throw IllegalArgumentException("أحد الأصناف لا ينتمي لهذه الفاتورة")
                    val returnable = origItem.quantity - origItem.returnedQuantity
                    if (input.quantity > returnable) {
                        throw IllegalStateException(
                            "الكمية المرتجعة لـ (${origItem.productName}) تتجاوز الكمية المتبقية القابلة للإرجاع"
                        )
                    }

                    // نسبة الخصم الإجمالي للفاتورة إن وُجدت حتى لا يعاد للعميل أكثر مما دفع
                    val itemNetTotal = ((origItem.totalAmount.toDouble() / origItem.quantity.toDouble()) * input.quantity).roundToLong()
                    val invoiceNetRatio = if (invoice.subtotal > 0L) {
                        (invoice.totalAmount.toDouble() / invoice.subtotal.toDouble()).coerceAtMost(1.5)
                    } else 1.0
                    val adjustedReturnLine = (itemNetTotal * invoiceNetRatio).roundToLong()
                    val lineCost = QuantityUtils.lineTotal(origItem.costPrice, input.quantity)

                    totalReturnAmount += adjustedReturnLine
                    totalReturnCost += lineCost

                    pendingReturnItems += ReturnItemEntity(
                        returnInvoiceId = 0L,
                        originalItemId = origItem.id,
                        productId = origItem.productId,
                        productName = origItem.productName,
                        quantity = input.quantity,
                        unitPrice = if (input.quantity > 0) (adjustedReturnLine * QuantityUtils.SCALE / input.quantity) else origItem.unitPrice,
                        costPrice = origItem.costPrice,
                        totalAmount = adjustedReturnLine
                    )
                }

                // تسوية الدين أولاً ثم رد النقد للباقي
                val debtReduction = min(totalReturnAmount, invoice.remainingAmount)
                val cashRefund = totalReturnAmount - debtReduction

                val now = System.currentTimeMillis()
                val returnNumber = numberGenerator.nextReturnNumber()
                val newReturnId = returnDao.insertReturn(
                    ReturnInvoiceEntity(
                        returnNumber = returnNumber,
                        originalInvoiceId = invoice.id,
                        invoiceType = InvoiceType.SALE,
                        partyId = customer.id,
                        date = now,
                        totalAmount = totalReturnAmount,
                        totalCost = totalReturnCost,
                        refundAmount = cashRefund,
                        debtAdjustment = debtReduction,
                        cashAccountId = account.id,
                        notes = notes.trim(),
                        createdAt = now
                    )
                )

                returnDao.insertReturnItems(pendingReturnItems.map { it.copy(returnInvoiceId = newReturnId) })

                // إعادة المخزون وتحديث returnedQuantity
                for (rItem in pendingReturnItems) {
                    saleDao.addReturnedQuantity(rItem.originalItemId, rItem.quantity)
                    val product = productDao.getProductById(rItem.productId)
                        ?: throw IllegalArgumentException("المنتج غير موجود")
                    val newStock = product.stockQuantity + rItem.quantity
                    productDao.updateStock(rItem.productId, rItem.quantity, now)
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = rItem.productId,
                            type = StockMovementType.RETURN_SALE,
                            quantity = rItem.quantity,
                            costPrice = rItem.costPrice,
                            refId = newReturnId,
                            date = now,
                            balanceAfter = newStock,
                            notes = "مرتجع بيع $returnNumber (فاتورة ${invoice.invoiceNumber})"
                        )
                    )
                }

                // تحديث رصيد العميل والفاتورة
                if (debtReduction > 0L) {
                    val newRemaining = invoice.remainingAmount - debtReduction
                    val newStatus = when {
                        newRemaining == 0L -> PaymentStatus.PAID
                        invoice.paidAmount == 0L -> PaymentStatus.UNPAID
                        else -> PaymentStatus.PARTIALLY_PAID
                    }
                    saleDao.updateInvoice(
                        invoice.copy(
                            remainingAmount = newRemaining,
                            paymentStatus = newStatus,
                            updatedAt = now
                        )
                    )
                    customerDao.updateBalance(customer.id, -debtReduction, now)
                }

                // صرف المبلغ المسترد نقداً من الصندوق
                if (cashRefund > 0L) {
                    cashDao.updateBalance(account.id, -cashRefund, now)
                    cashDao.insertTransaction(
                        CashTransactionEntity(
                            cashAccountId = account.id,
                            type = CashTransactionType.OUT,
                            source = CashSource.RETURN_SALE,
                            refId = newReturnId,
                            amount = cashRefund,
                            date = now,
                            balanceAfter = account.balance - cashRefund,
                            notes = "رد نقدي لمرتجع مبيعات $returnNumber"
                        )
                    )
                }

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "مرتجع مبيعات",
                        entityName = "المرتجعات",
                        entityId = newReturnId,
                        details = "مرتجع $returnNumber للفاتورة ${invoice.invoiceNumber} بقيمة ${MoneyUtils.format(totalReturnAmount)}",
                        timestamp = now
                    )
                )

                newReturnId
            }
            AppResult.Success(returnId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل مرتجع المبيعات", e)
        }
    }
}
