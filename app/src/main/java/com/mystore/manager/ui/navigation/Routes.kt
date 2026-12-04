package com.mystore.manager.ui.navigation

object Routes {
    const val DASHBOARD = "dashboard"
    const val POS_SALE = "pos_sale"
    const val PRODUCTS = "products"
    const val INVOICES = "invoices"
    const val DEBTS = "debts"

    const val PRODUCT_FORM = "product_form/{productId}"
    fun productForm(productId: Long = 0L) = "product_form/$productId"

    const val LOW_STOCK = "low_stock"
    const val BARCODE_SCANNER = "barcode_scanner"
    const val PURCHASE_CREATE = "purchase_create"

    const val SALE_INVOICE_DETAIL = "sale_invoice/{invoiceId}"
    fun saleInvoiceDetail(invoiceId: Long) = "sale_invoice/$invoiceId"

    const val PURCHASE_INVOICE_DETAIL = "purchase_invoice/{invoiceId}"
    fun purchaseInvoiceDetail(invoiceId: Long) = "purchase_invoice/$invoiceId"

    const val CUSTOMERS = "customers"
    const val SUPPLIERS = "suppliers"

    const val STATEMENT = "statement/{partyType}/{partyId}"
    fun customerStatement(customerId: Long) = "statement/CUSTOMER/$customerId"
    fun supplierStatement(supplierId: Long) = "statement/SUPPLIER/$supplierId"

    const val CASH_AND_EXPENSES = "cash_and_expenses"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val SECURITY_SETTINGS = "security_settings"
    const val BACKUP = "backup"
    const val AUDIT_LOG = "audit_log"
}
