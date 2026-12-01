package com.mystore.manager.data.local.entity

/** وحدة المنتج */
enum class ProductUnit(val title: String) {
    PIECE("قطعة"),
    BOX("كرتون"),
    KILO("كيلو"),
    GRAM("غرام"),
    METER("متر"),
    LITER("ليتر"),
    BAG("كيس"),
    DOZEN("دزينة")
}

/** طريقة الدفع في الفاتورة */
enum class PaymentType(val title: String) {
    CASH("نقدي"),
    CREDIT("آجل (دين)"),
    PARTIAL("دفع جزئي"),
    BANK_TRANSFER("تحويل بنكي")
}

/** حالة سداد الفاتورة */
enum class PaymentStatus(val title: String) {
    PAID("مدفوعة"),
    PARTIALLY_PAID("مدفوعة جزئياً"),
    UNPAID("غير مدفوعة"),
    OVERDUE("متأخرة")
}

/** نوع الفاتورة المرتبطة بدفعة أو مرتجع */
enum class InvoiceType(val title: String) {
    SALE("فاتورة بيع"),
    PURCHASE("فاتورة شراء"),
    GENERAL("على الحساب")
}

/** الطرف: عميل أو مورد */
enum class PartyType(val title: String) {
    CUSTOMER("عميل"),
    SUPPLIER("مورد")
}

/** نوع حساب الصندوق */
enum class CashAccountType(val title: String) {
    CASH("صندوق نقدي"),
    BANK("حساب بنكي"),
    WALLET("محفظة إلكترونية")
}

/** اتجاه الحركة النقدية */
enum class CashTransactionType(val title: String) {
    IN("قبض"),
    OUT("صرف"),
    TRANSFER_IN("تحويل وارد"),
    TRANSFER_OUT("تحويل صادر")
}

/** مصدر الحركة النقدية */
enum class CashSource(val title: String) {
    SALE("مبيعات"),
    PURCHASE("مشتريات"),
    EXPENSE("مصروف"),
    INCOME("دخل آخر"),
    CUSTOMER_PAYMENT("دفعة من عميل"),
    SUPPLIER_PAYMENT("دفعة لمورد"),
    TRANSFER("تحويل بين الحسابات"),
    RETURN_SALE("مرتجع مبيعات"),
    RETURN_PURCHASE("مرتجع مشتريات"),
    INITIAL("رصيد افتتاحي"),
    ADJUSTMENT("تسوية صندوق")
}

/** نوع حركة المخزون */
enum class StockMovementType(val title: String) {
    SALE("بيع"),
    PURCHASE("شراء"),
    RETURN_SALE("مرتجع مبيعات"),
    RETURN_PURCHASE("مرتجع مشتريات"),
    ADJUSTMENT_IN("تسوية جرد (زيادة)"),
    ADJUSTMENT_OUT("تسوية جرد (نقص)"),
    INITIAL("رصيد افتتاحي")
}
