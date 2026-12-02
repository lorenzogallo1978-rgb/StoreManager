package com.mystore.manager.domain.usecase

import com.mystore.manager.core.util.AppResult
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.domain.model.PartyStatement
import com.mystore.manager.domain.model.StatementEntryType
import com.mystore.manager.domain.model.StatementLine
import javax.inject.Inject

/**
 * بناء كشف حساب تفصيلي لعميل أو مورد (فواتير + دفعات + مرتجعات + الرصيد الجاري).
 */
class GetPartyStatementUseCase @Inject constructor(
    db: AppDatabase
) {
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val paymentDao = db.paymentDao()
    private val returnDao = db.returnDao()

    suspend fun forCustomer(customerId: Long): AppResult<PartyStatement> {
        val customer = customerDao.getCustomerById(customerId)
            ?: return AppResult.Error("العميل غير موجود")

        val invoices = saleDao.getInvoicesForCustomerSync(customerId)
        val payments = paymentDao.getPaymentsForPartySync(customerId, PartyType.CUSTOMER)
        val returns = returnDao.getReturnsForPartySync(customerId, InvoiceType.SALE)

        val rawLines = mutableListOf<StatementLine>()

        for (inv in invoices) {
            rawLines += StatementLine(
                date = inv.date,
                type = StatementEntryType.INVOICE,
                referenceNumber = inv.invoiceNumber,
                description = "فاتورة بيع${if (inv.paidAmount > 0) " (مدفوع عند الإنشاء: ${inv.paidAmount})" else ""}",
                debit = inv.totalAmount,
                credit = inv.paidAmount,
                runningBalance = 0L,
                refId = inv.id
            )
        }
        for (ret in returns) {
            rawLines += StatementLine(
                date = ret.date,
                type = StatementEntryType.RETURN,
                referenceNumber = ret.returnNumber,
                description = "مرتجع مبيعات (تسوية دين)",
                debit = 0L,
                credit = ret.debtAdjustment,
                runningBalance = 0L,
                refId = ret.id
            )
        }
        for (pay in payments) {
            rawLines += StatementLine(
                date = pay.date,
                type = StatementEntryType.PAYMENT,
                referenceNumber = pay.paymentNumber,
                description = pay.notes.ifBlank { "دفعة نقدية من العميل" },
                debit = 0L,
                credit = pay.amount,
                runningBalance = 0L,
                refId = pay.id
            )
        }

        val sorted = rawLines.sortedBy { it.date }
        var running = 0L
        val finalLines = sorted.map { line ->
            running += (line.debit - line.credit)
            line.copy(runningBalance = running)
        }

        return AppResult.Success(
            PartyStatement(
                partyId = customer.id,
                partyName = customer.name,
                partyPhone = customer.phone,
                totalInvoices = invoices.sumOf { it.totalAmount },
                totalReturns = returns.sumOf { it.totalAmount },
                totalPayments = invoices.sumOf { it.paidAmount } + payments.sumOf { it.amount },
                currentBalance = customer.currentBalance,
                lines = finalLines
            )
        )
    }

    suspend fun forSupplier(supplierId: Long): AppResult<PartyStatement> {
        val supplier = supplierDao.getSupplierById(supplierId)
            ?: return AppResult.Error("المورد غير موجود")

        val invoices = purchaseDao.getInvoicesForSupplierSync(supplierId)
        val payments = paymentDao.getPaymentsForPartySync(supplierId, PartyType.SUPPLIER)
        val returns = returnDao.getReturnsForPartySync(supplierId, InvoiceType.PURCHASE)

        val rawLines = mutableListOf<StatementLine>()

        for (inv in invoices) {
            rawLines += StatementLine(
                date = inv.date,
                type = StatementEntryType.INVOICE,
                referenceNumber = inv.invoiceNumber,
                description = "فاتورة شراء${if (inv.paidAmount > 0) " (مدفوع عند الشراء: ${inv.paidAmount})" else ""}",
                debit = inv.totalAmount,
                credit = inv.paidAmount,
                runningBalance = 0L,
                refId = inv.id
            )
        }
        for (ret in returns) {
            rawLines += StatementLine(
                date = ret.date,
                type = StatementEntryType.RETURN,
                referenceNumber = ret.returnNumber,
                description = "مرتجع مشتريات (خصم من المستحق)",
                debit = 0L,
                credit = ret.debtAdjustment,
                runningBalance = 0L,
                refId = ret.id
            )
        }
        for (pay in payments) {
            rawLines += StatementLine(
                date = pay.date,
                type = StatementEntryType.PAYMENT,
                referenceNumber = pay.paymentNumber,
                description = pay.notes.ifBlank { "دفعة سداد للمورد" },
                debit = 0L,
                credit = pay.amount,
                runningBalance = 0L,
                refId = pay.id
            )
        }

        val sorted = rawLines.sortedBy { it.date }
        var running = 0L
        val finalLines = sorted.map { line ->
            running += (line.debit - line.credit)
            line.copy(runningBalance = running)
        }

        return AppResult.Success(
            PartyStatement(
                partyId = supplier.id,
                partyName = supplier.name,
                partyPhone = supplier.phone,
                totalInvoices = invoices.sumOf { it.totalAmount },
                totalReturns = returns.sumOf { it.totalAmount },
                totalPayments = invoices.sumOf { it.paidAmount } + payments.sumOf { it.amount },
                currentBalance = supplier.currentBalance,
                lines = finalLines
            )
        )
    }
}
