package com.mystore.manager

import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * اختبارات وحدة لمعالجة مبالغ الليرة والكميات الكسرية.
 */
class MoneyAndQuantityUtilsTest {

    @Test
    fun moneyFormat_formatsLargeLiraValuesCorrectly() {
        assertEquals("150,000 ل.س", MoneyUtils.format(150_000L, "ل.س"))
        assertEquals("0 ل.س", MoneyUtils.format(0L, "ل.س"))
        assertEquals("1,250,000", MoneyUtils.formatNumberOnly(1_250_000L))
    }

    @Test
    fun moneyParseToLong_handlesArabicDigitsAndCommas() {
        assertEquals(250_000L, MoneyUtils.parseToLong("٢٥٠٬٠٠٠".replace('٬', ',')))
        assertEquals(250_000L, MoneyUtils.parseToLong("٢٥٠,٠٠٠"))
        assertEquals(15_500L, MoneyUtils.parseToLong("15,500"))
        assertEquals(0L, MoneyUtils.parseToLong("   "))
        assertEquals(0L, MoneyUtils.parseToLong("abc"))
    }

    @Test
    fun percentageOf_roundsAccurately() {
        assertEquals(15_000L, MoneyUtils.percentageOf(150_000L, 10.0))
        assertEquals(7_500L, MoneyUtils.percentageOf(50_000L, 15.0))
        assertEquals(0L, MoneyUtils.percentageOf(100_000L, 0.0))
        assertEquals(0L, MoneyUtils.percentageOf(0L, 15.0))
    }

    @Test
    fun quantityUtils_handlesWholeAndFractionalUnits() {
        assertEquals(1_000L, QuantityUtils.fromWhole(1L))
        assertEquals(1_500L, QuantityUtils.parseFromInput("1.5"))
        assertEquals(250L, QuantityUtils.parseFromInput("٠.٢٥"))
        assertEquals("3 قطعة", QuantityUtils.toDisplay(3_000L, "قطعة"))
        assertEquals("1.5 كيلو", QuantityUtils.toDisplay(1_500L, "كيلو"))
    }

    @Test
    fun lineTotal_calculatesFractionalQuantityPriceCorrectly() {
        // 1.5 كيلو بسعر 12,000 ليرة للكيلو = 18,000 ليرة
        assertEquals(18_000L, QuantityUtils.lineTotal(unitPrice = 12_000L, milliQuantity = 1_500L))
        // 0.25 متر بسعر 20,000 ليرة = 5,000 ليرة
        assertEquals(5_000L, QuantityUtils.lineTotal(unitPrice = 20_000L, milliQuantity = 250L))
    }
}
