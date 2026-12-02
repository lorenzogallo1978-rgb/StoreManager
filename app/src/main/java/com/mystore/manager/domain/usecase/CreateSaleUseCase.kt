package com.mystore.manager.domain.usecase

import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.DocumentNumberGenerator
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SaleItemEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.StockMovementType
import com.mystore.manager.domain.model.CreditLimitExceededException
import com.mystore.manager.domain.model.SaleDraft
import javax.inject.Inject

/**
 * إنشاء فاتورة بيع كاملة داخل معاملة واحدة (@Transaction):
 * - التحقق من توفر الكمية في المخزون لكل صنف.
 * - حساب الخصم والضريبة والتكلفة.
 * - التحقق من الحد الائتماني للعميل.
 * - خصم المخزون وتسجيل حركاته.
 * - تحديث رصيد الصندوق (للمدفوع) ورصيد العميل (للمتبقي ديناً).
 */
class CreateSaleUseCase @Inject constructor(
    private val db: AppDatabase,
    private val numberGenerator: DocumentNumberGenerator
) {
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val cashDao = db.cashDao()
    private val saleDao = db.saleDao()
    private val stockMovementDao = db.stockMovementDao()
    private val auditDao = db.auditDao()

    suspend operator fun invoke(draft: SaleDraft): AppResult<Long> {
        if (draft.items.isEmpty()) {
            return AppResult.Error("الفاتورة فارغة، أضف صنفاً واحداً على الأقل")
        }
        if (draft.items.any { it.quantity <= 0L }) {
            return AppResult.Error("يجب أن تكون الكمية أكبر من صفر لجميع الأصناف")
        }
        if (draft.items.any { it.unitPrice < 0L || it.discountAmount < 0L }) {
            return AppResult.Error("الأسعار والخصومات لا يمكن أن تكون سالبة")
        }

        return try {
            val invoiceId = db.withTransaction {
                val customer = customerDao.getCustomerById(draft.customerId)
                    ?: throw IllegalArgumentException("العميل المحدد غير موجود")
                val account = cashDao.getAccountById(draft.cashAccountId)
                    ?: throw IllegalArgumentException("حساب الصندوق المحدد غير موجود")

                // تجميع الكميات المطلوبة لكل منتج (في حال تكرّر نفس المنتج في أكثر من سطر)
                val requestedByProduct = draft.items.groupBy { it.product.id }
                    .mapValues { (_, list) -> list.sumOf { it.quantity } }

                val productsMap = productDao.getProductsByIds(requestedByProduct.keys.toList())
                    .associateBy { it.id }

                for ((productId, totalQty) in requestedByProduct) {
                    val product = productsMap[productId]
                        ?: throw IllegalArgumentException("أحد المنتجات لم يعد موجوداً")
                    if (product.stockQuantity < totalQty) {
                        val available = QuantityUtils.toDisplay(product.stockQuantity, product.unit.title)
                        val needed = QuantityUtils.toDisplay(totalQty, product.unit.title)
                        throw IllegalStateException(
                            "الكمية غير كافية للمنتج (${product.name}): المتاح $available، المطلوب $needed"
                        )
                    }
                }

                // حساب بنود الفاتورة
                var subtotal = 0L
                var totalCost = 0L
                val pendingItems = mutableListOf<SaleItemEntity>()

                for (cartItem in draft.items) {
                    val product = productsMap.getValue(cartItem.product.id)
                    val lineSub = QuantityUtils.lineTotal(cartItem.unitPrice, cartItem.quantity)
                    val lineDisc = cartItem.discountAmount.coerceIn(0L, lineSub)
                    val lineTotal = lineSub - lineDisc
                    val lineCost = QuantityUtils.lineTotal(product.buyPrice, cartItem.quantity)

                    subtotal += lineTotal
                    totalCost += lineCost

                    pendingItems += SaleItemEntity(
                        saleInvoiceId = 0L,
                        productId = product.id,
                        productName = product.name,
                        unit = product.unit.title,
                        unitPrice = cartItem.unitPrice,
                        costPrice = product.buyPrice,
                        quantity = cartItem.quantity,
                        subtotal = lineSub,
                        discountAmount = lineDisc,
                        totalAmount = lineTotal
                    )
                }

                val invoiceDiscount = if (draft.isDiscountPercentage) {
                    MoneyUtils.percentageOf(subtotal, draft.discountPercentage).coerceIn(0L, subtotal)
                } else {
                    draft.discountAmountSafe(subtotal)
                }

                val afterDiscount = (subtotal - invoiceDiscount).coerceAtLeast(0L)
                val taxAmount = if (draft.applyTax && draft.taxRate > 0.0) {
                    MoneyUtils.percentageOf(afterDiscount, draft.taxRate)
                } else {
                    0L
                }
                val totalAmount = afterDiscount + taxAmount

                val effectivePaid = when (draft.paymentType) {
                    PaymentType.CASH, PaymentType.BANK_TRANSFER -> {
                        if (draft.paidAmount > 0L) draft.paidAmount else totalAmount
                    }
                    PaymentType.CREDIT -> 0L
                    PaymentType.PARTIAL -> draft.paidAmount
                }

                if (effectivePaid < 0L || effectivePaid > totalAmount) {
                    throw IllegalArgumentException(
                        "المبلغ المدفوع (${MoneyUtils.format(effectivePaid)}) غير صالح لإجمالي الفاتورة (${MoneyUtils.format(totalAmount)})"
                    )
                }

                val remaining = totalAmount - effectivePaid
                if (remaining > 0L && customer.id == DatabaseSeeder.CASH_CUSTOMER_ID) {
                    throw IllegalStateException("لا يمكن تسجيل دين على (زبون نقدي)، اختر عميلاً محدداً")
                }

                if (remaining > 0L && !draft.ignoreCreditLimit && customer.creditLimit > 0L) {
                    val newBalance = customer.currentBalance + remaining
                    if (newBalance > customer.creditLimit) {
                        throw CreditLimitExceededException(
                            customerName = customer.name,
                            currentDebt = customer.currentBalance,
                            newDebt = newBalance,
                            creditLimit = customer.creditLimit
                        )
                    }
                }

                val status = when {
                    remaining == 0L -> PaymentStatus.PAID
                    effectivePaid == 0L -> PaymentStatus.UNPAID
                    else -> PaymentStatus.PARTIALLY_PAID
                }

                val invoiceNumber = numberGenerator.nextSaleNumber()
                val newInvoiceId = saleDao.insertInvoice(
                    SaleInvoiceEntity(
                        invoiceNumber = invoiceNumber,
                        customerId = customer.id,
                        date = draft.date,
                        dueDate = if (remaining > 0L) draft.dueDate else null,
                        subtotal = subtotal,
                        discountAmount = invoiceDiscount,
                        taxRate = if (draft.applyTax) draft.taxRate else 0.0,
                        taxAmount = taxAmount,
                        totalAmount = totalAmount,
                        totalCost = totalCost,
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

                saleDao.insertInvoiceItems(pendingItems.map { it.copy(saleInvoiceId = newInvoiceId) })

                // خصم المخزون وتسجيل حركات المخزون
                val runningStock = productsMap.mapValues { it.value.stockQuantity }.toMutableMap()
                for (item in pendingItems) {
                    val newBalance = runningStock.getValue(item.productId) - item.quantity
                    runningStock[item.productId] = newBalance
                    productDao.updateStock(item.productId, -item.quantity, draft.date)
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = item.productId,
                            type = StockMovementType.SALE,
                            quantity = -item.quantity,
                            costPrice = item.costPrice,
                            refId = newInvoiceId,
                            date = draft.date,
                            balanceAfter = newBalance,
                            notes = "فاتورة بيع $invoiceNumber"
                        )
                    )
                }

                // تحديث الصندوق إن وُجد مبلغ مقبوض
                if (effectivePaid > 0L) {
                    cashDao.updateBalance(account.id, effectivePaid, draft.date)
                    cashDao.insertTransaction(
                        CashTransactionEntity(
                            cashAccountId = account.id,
                            type = CashTransactionType.IN,
                            source = CashSource.SALE,
                            refId = newInvoiceId,
                            amount = effectivePaid,
                            date = draft.date,
                            balanceAfter = account.balance + effectivePaid,
                            notes = "تحصيل فاتورة بيع $invoiceNumber (${customer.name})"
                        )
                    )
                }

                // تحديث دين العميل إن وُجد متبقٍ
                if (remaining > 0L) {
                    customerDao.updateBalance(customer.id, remaining, draft.date)
                }

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "فاتورة بيع",
                        entityName = "المبيعات",
                        entityId = newInvoiceId,
                        details = "فاتورة $invoiceNumber للعميل ${customer.name} بقيمة ${MoneyUtils.format(totalAmount)} (مدفوع: ${MoneyUtils.format(effectivePaid)})",
                        timestamp = draft.date
                    )
                )

                newInvoiceId
            }
            AppResult.Success(invoiceId)
        } catch (e: CreditLimitExceededException) {
            AppResult.Error(
                "تنبيه الحد الائتماني: دين ${e.customerName} سيصل إلى ${MoneyUtils.format(e.newDebt)} متجاوزاً الحد (${MoneyUtils.format(e.creditLimit)})",
                e
            )
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ فاتورة البيع", e)
        }
    }

    private fun SaleDraft.discountAmountSafe(subtotal: Long): Long =
        invoiceDiscount.coerceIn(0L, subtotal)
}
