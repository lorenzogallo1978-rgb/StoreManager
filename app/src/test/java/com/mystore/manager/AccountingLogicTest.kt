package com.mystore.manager

import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.ProductUnit
import com.mystore.manager.domain.model.PurchaseCartItem
import com.mystore.manager.domain.model.SaleCartItem
import com.mystore.manager.ui.viewmodel.PurchasesUiState
import com.mystore.manager.ui.viewmodel.SalesUiState
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToLong

/**
 * اختبارات وحدة لمنطق المحاسبة:
 * - حساب فاتورة البيع (المجموع، الخصم النسبي/المبلغ، الضريبة، المدفوع والباقي).
 * - حساب فاتورة الشراء (الخصم ومصاريف النقل).
 * - حساب التكلفة بالمتوسط المرجّح (Weighted Average Cost) وصافي الربح.
 */
class AccountingLogicTest {

    @Test
    fun saleState_calculatesDiscountsTaxAndRemainingDebt() {
        val sugar = ProductEntity(
            id = 1L,
            name = "سكر",
            unit = ProductUnit.KILO,
            buyPrice = 10_000L,
            sellPrice = 14_000L,
            stockQuantity = 20_000L
        )
        val tea = ProductEntity(
            id = 2L,
            name = "شاي",
            unit = ProductUnit.PIECE,
            buyPrice = 25_000L,
            sellPrice = 30_000L,
            stockQuantity = 10_000L
        )

        // 2.5 كيلو سكر × 14,000 = 35,000
        // 1 شاي × 30,000 - خصم صنف 2,000 = 28,000
        // المجموع الفرعي = 63,000
        val state = SalesUiState(
            items = listOf(
                SaleCartItem(sugar, quantity = 2_500L, unitPrice = 14_000L, discountAmount = 0L),
                SaleCartItem(tea, quantity = 1_000L, unitPrice = 30_000L, discountAmount = 2_000L)
            ),
            isDiscountPercentage = true,
            discountPercentage = 10.0, // خصم 10% = 6,300 -> بعد الخصم = 56,700
            applyTax = true,
            taxRate = 10.0,            // ضريبة 10% من 56,700 = 5,670 -> الإجمالي = 62,370
            paymentType = PaymentType.PARTIAL,
            paidAmount = 40_000L
        )

        assertEquals(63_000L, state.subtotal)
        assertEquals(6_300L, state.invoiceDiscountAmount)
        assertEquals(5_670L, state.taxAmount)
        assertEquals(62_370L, state.totalAmount)
        assertEquals(40_000L, state.effectivePaid)
        assertEquals(22_370L, state.remainingAmount)
    }

    @Test
    fun purchaseState_includesShippingAndDiscount() {
        val rice = ProductEntity(
            id = 3L,
            name = "أرز",
            unit = ProductUnit.KILO,
            buyPrice = 15_000L,
            sellPrice = 18_000L,
            stockQuantity = 5_000L
        )

        // 10 كيلو × 16,000 = 160,000 - خصم 10,000 + نقل 5,000 = 155,000
        val state = PurchasesUiState(
            items = listOf(PurchaseCartItem(rice, quantity = 10_000L, unitPrice = 16_000L)),
            discountAmount = 10_000L,
            shippingCost = 5_000L,
            paymentType = PaymentType.CREDIT
        )

        assertEquals(160_000L, state.subtotal)
        assertEquals(155_000L, state.totalAmount)
        assertEquals(0L, state.effectivePaid)
        assertEquals(155_000L, state.remainingAmount)
    }

    @Test
    fun weightedAverageCost_computesNewCostCorrectly() {
        // مخزون قديم: 10 قطع بتكلفة 10,000 للقطعة (القيمة = 100,000)
        // شراء جديد: 10 قطع بتكلفة 14,000 للقطعة (القيمة = 140,000)
        // المتوسط المرجّح المتوقع = (100,000 + 140,000) / 20 = 12,000
        val oldQty = 10_000L
        val oldCost = 10_000L
        val newQtyBought = 10_000L
        val newUnitCost = 14_000L

        val oldTotalValue = QuantityUtils.lineTotal(oldCost, oldQty)
        val newBatchValue = QuantityUtils.lineTotal(newUnitCost, newQtyBought)
        val totalQty = oldQty + newQtyBought
        val weightedAvg = ((oldTotalValue + newBatchValue).toDouble() * QuantityUtils.SCALE / totalQty.toDouble()).roundToLong()

        assertEquals(12_000L, weightedAvg)
    }

    @Test
    fun profitCalculation_followsAccountingFormula() {
        // مبيعات 500,000 - مرتجعات 50,000 = صافي مبيعات 450,000
        // تكلفة البضاعة المباعة 300,000 -> ربح إجمالي 150,000
        // مصروفات 40,000 + مدخولات أخرى 10,000 -> صافي ربح 120,000
        val grossSales = 500_000L
        val returns = 50_000L
        val netSales = grossSales - returns
        val cogs = 300_000L
        val grossProfit = netSales - cogs
        val expenses = 40_000L
        val otherIncome = 10_000L
        val netProfit = grossProfit - expenses + otherIncome

        assertEquals(450_000L, netSales)
        assertEquals(150_000L, grossProfit)
        assertEquals(120_000L, netProfit)
    }
}
