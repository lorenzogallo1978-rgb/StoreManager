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
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.PurchaseItemEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.StockMovementType
import com.mystore.manager.domain.model.PurchaseDraft
import javax.inject.Inject
import kotlin.math.roundToLong

/**
 * إنشاء فاتورة شراء داخل معاملة واحدة:
 * - زيادة المخزون وتسجيل حركاته.
 * - تحديث تكلفة الشراء للمنتج بطريقة المتوسط المرجّح (Weighted Average Cost)
 *   مع توزيع نسبي للخصم ومصاريف النقل.
 * - خصم المدفوع من الصندوق، وتسجيل المتبقي ديناً علينا للمورد.
 */
class CreatePurchaseUseCase @Inject constructor(
    private val db: AppDatabase,
    private val numberGenerator: DocumentNumberGenerator
) {
    private val productDao = db.productDao()
    private val supplierDao = db.supplierDao()
    private val cashDao = db.cashDao()
    private val purchaseDao = db.purchaseDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    suspend operator fun invoke(draft: PurchaseDraft): AppResult<Long> {
        if (draft.items.isEmpty()) {
            return AppResult.Error("فاتورة الشراء فارغة، أضف صنفاً واحداً على الأقل")
        }
        if (draft.items.any { it.quantity <= 0L }) {
            return AppResult.Error("الكمية يجب أن تكون أكبر من صفر")
        }
        if (draft.items.any { it.unitPrice < 0L } || draft.discountAmount < 0L || draft.shippingCost < 0L) {
            return AppResult.Error("المبالغ لا يمكن أن تكون سالبة")
        }

        return try {
            val invoiceId = db.withTransaction {
                val supplier = supplierDao.getSupplierById(draft.supplierId)
                    ?: throw IllegalArgumentException("المورد المحدد غير موجود")
                val account = cashDao.getAccountById(draft.cashAccountId)
                    ?: throw IllegalArgumentException("حساب الصندوق غير موجود")

                val productIds = draft.items.map { it.product.id }.distinct()
                val productsMap = productDao.getProductsByIds(productIds).associateBy { it.id }

                var subtotal = 0L
                val pendingItems = draft.items.map { item ->
                    val product = productsMap[item.product.id]
                        ?: throw IllegalArgumentException("أحد المنتجات غير موجود")
                    val lineTotal = QuantityUtils.lineTotal(item.unitPrice, item.quantity)
                    subtotal += lineTotal
                    PurchaseItemEntity(
                        purchaseInvoiceId = 0L,
                        productId = product.id,
                        productName = product.name,
                        unit = product.unit.title,
                        unitPrice = item.unitPrice,
                        quantity = item.quantity,
                        totalAmount = lineTotal
                    )
                }

                val discount = draft.discountAmount.coerceIn(0L, subtotal)
                val totalAmount = (subtotal - discount + draft.shippingCost).coerceAtLeast(0L)

                val effectivePaid = when (draft.paymentType) {
                    PaymentType.CASH, PaymentType.BANK_TRANSFER -> {
                        if (draft.paidAmount > 0L) draft.paidAmount else totalAmount
                    }
                    PaymentType.CREDIT -> 0L
                    PaymentType.PARTIAL -> draft.paidAmount
                }

                if (effectivePaid < 0L || effectivePaid > totalAmount) {
                    throw IllegalArgumentException("المبلغ المدفوع غير صالح لإجمالي الفاتورة")
                }

                if (effectivePaid > 0L && !draft.allowNegativeCash && account.balance < effectivePaid) {
                    throw IllegalStateException(
                        "رصيد (${account.name}) هو ${MoneyUtils.format(account.balance)} ولا يكفي لدفع ${MoneyUtils.format(effectivePaid)}"
                    )
                }

                val remaining = totalAmount - effectivePaid
                val status = when {
                    remaining == 0L -> PaymentStatus.PAID
                    effectivePaid == 0L -> PaymentStatus.UNPAID
                    else -> PaymentStatus.PARTIALLY_PAID
                }

                val invoiceNumber = numberGenerator.nextPurchaseNumber()
                val newInvoiceId = purchaseDao.insertInvoice(
                    PurchaseInvoiceEntity(
                        invoiceNumber = invoiceNumber,
                        supplierId = supplier.id,
                        supplierInvoiceRef = draft.supplierInvoiceRef.trim(),
                        date = draft.date,
                        dueDate = if (remaining > 0L) draft.dueDate else null,
                        subtotal = subtotal,
                        discountAmount = discount,
                        shippingCost = draft.shippingCost,
                        totalAmount = totalAmount,
                        paidAmount = effectivePaid,
                        remainingAmount = remaining,
                        paymentType = draft.paymentType,
                        paymentStatus = status,
                        cashAccountId = account.id,
                        notes = draft.notes.trim(),
                        createdAt = draft.date,
                        updatedAt = draft.date
                    )
                )

                purchaseDao.insertInvoiceItems(pendingItems.map { it.copy(purchaseInvoiceId = newInvoiceId) })

                // معامل توزيع الخصم والشحن على تكلفة الوحدة
                val costFactor = if (subtotal > 0L) totalAmount.toDouble() / subtotal.toDouble() else 1.0

                // تتبع الكمية والتكلفة الجارية لكل منتج في حال تكرر في نفس الفاتورة
                val runningQty = productsMap.mapValues { it.value.stockQuantity.coerceAtLeast(0L) }.toMutableMap()
                val runningCost = productsMap.mapValues { it.value.buyPrice }.toMutableMap()

                for (item in pendingItems) {
                    val effectiveUnitCost = (item.unitPrice * costFactor).roundToLong()
                    val oldQty = runningQty.getValue(item.productId)
                    val oldCost = runningCost.getValue(item.productId)

                    val oldTotalValue = QuantityUtils.lineTotal(oldCost, oldQty)
                    val newBatchValue = QuantityUtils.lineTotal(effectiveUnitCost, item.quantity)
                    val newQty = oldQty + item.quantity

                    val weightedAvgCost = if (newQty > 0L) {
                        ((oldTotalValue + newBatchValue).toDouble() * QuantityUtils.SCALE / newQty.toDouble()).roundToLong()
                    } else {
                        effectiveUnitCost
                    }

                    runningQty[item.productId] = newQty
                    runningCost[item.productId] = weightedAvgCost

                    productDao.updateStock(item.productId, item.quantity, draft.date)
                    productDao.updateCostPrice(item.productId, weightedAvgCost, draft.date)

                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = item.productId,
                            type = StockMovementType.PURCHASE,
                            quantity = item.quantity,
                            costPrice = effectiveUnitCost,
                            refId = newInvoiceId,
                            date = draft.date,
                            balanceAfter = newQty,
                            notes = "فاتورة شراء $invoiceNumber"
                        )
                    )
                }

                if (effectivePaid > 0L) {
                    cashDao.updateBalance(account.id, -effectivePaid, draft.date)
                    cashDao.insertTransaction(
                        CashTransactionEntity(
                            cashAccountId = account.id,
                            type = CashTransactionType.OUT,
                            source = CashSource.PURCHASE,
                            refId = newInvoiceId,
                            amount = effectivePaid,
                            date = draft.date,
                            balanceAfter = account.balance - effectivePaid,
                            notes = "سداد فاتورة شراء $invoiceNumber (${supplier.name})"
                        )
                    )
                }

                if (remaining > 0L) {
                    supplierDao.updateBalance(supplier.id, remaining, draft.date)
                }

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "فاتورة شراء",
                        entityName = "المشتريات",
                        entityId = newInvoiceId,
                        details = "شراء $invoiceNumber من ${supplier.name} بقيمة ${MoneyUtils.format(totalAmount)} (مدفوع: ${MoneyUtils.format(effectivePaid)})",
                        timestamp = draft.date
                    )
                )

                newInvoiceId
            }
            AppResult.Success(invoiceId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ فاتورة الشراء", e)
        }
    }
}
