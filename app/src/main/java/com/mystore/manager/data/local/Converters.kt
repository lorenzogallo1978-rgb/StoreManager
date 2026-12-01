package com.mystore.manager.data.local

import androidx.room.TypeConverter
import com.mystore.manager.data.local.entity.CashAccountType
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.data.local.entity.PaymentStatus
import com.mystore.manager.data.local.entity.PaymentType
import com.mystore.manager.data.local.entity.ProductUnit
import com.mystore.manager.data.local.entity.StockMovementType

/**
 * تحويل الـ Enums إلى نصوص لتخزينها في SQLite والعكس.
 * عند قراءة قيمة غير معروفة (من إصدار أقدم مثلاً) نعيد قيمة افتراضية بدل الانهيار.
 */
class Converters {

    @TypeConverter fun fromProductUnit(v: ProductUnit): String = v.name
    @TypeConverter fun toProductUnit(v: String): ProductUnit =
        runCatching { ProductUnit.valueOf(v) }.getOrDefault(ProductUnit.PIECE)

    @TypeConverter fun fromPaymentType(v: PaymentType): String = v.name
    @TypeConverter fun toPaymentType(v: String): PaymentType =
        runCatching { PaymentType.valueOf(v) }.getOrDefault(PaymentType.CASH)

    @TypeConverter fun fromPaymentStatus(v: PaymentStatus): String = v.name
    @TypeConverter fun toPaymentStatus(v: String): PaymentStatus =
        runCatching { PaymentStatus.valueOf(v) }.getOrDefault(PaymentStatus.UNPAID)

    @TypeConverter fun fromInvoiceType(v: InvoiceType): String = v.name
    @TypeConverter fun toInvoiceType(v: String): InvoiceType =
        runCatching { InvoiceType.valueOf(v) }.getOrDefault(InvoiceType.GENERAL)

    @TypeConverter fun fromPartyType(v: PartyType): String = v.name
    @TypeConverter fun toPartyType(v: String): PartyType =
        runCatching { PartyType.valueOf(v) }.getOrDefault(PartyType.CUSTOMER)

    @TypeConverter fun fromCashAccountType(v: CashAccountType): String = v.name
    @TypeConverter fun toCashAccountType(v: String): CashAccountType =
        runCatching { CashAccountType.valueOf(v) }.getOrDefault(CashAccountType.CASH)

    @TypeConverter fun fromCashTransactionType(v: CashTransactionType): String = v.name
    @TypeConverter fun toCashTransactionType(v: String): CashTransactionType =
        runCatching { CashTransactionType.valueOf(v) }.getOrDefault(CashTransactionType.IN)

    @TypeConverter fun fromCashSource(v: CashSource): String = v.name
    @TypeConverter fun toCashSource(v: String): CashSource =
        runCatching { CashSource.valueOf(v) }.getOrDefault(CashSource.ADJUSTMENT)

    @TypeConverter fun fromStockMovementType(v: StockMovementType): String = v.name
    @TypeConverter fun toStockMovementType(v: String): StockMovementType =
        runCatching { StockMovementType.valueOf(v) }.getOrDefault(StockMovementType.ADJUSTMENT_IN)
}
