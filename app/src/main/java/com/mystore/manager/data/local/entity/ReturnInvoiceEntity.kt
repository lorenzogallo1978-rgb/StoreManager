package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** فاتورة مرتجع (مبيعات أو مشتريات). */
@Entity(
    tableName = "return_invoices",
    foreignKeys = [
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["returnNumber"], unique = true),
        Index(value = ["originalInvoiceId", "invoiceType"]),
        Index(value = ["partyId"]),
        Index(value = ["cashAccountId"]),
        Index(value = ["date"])
    ]
)
data class ReturnInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val returnNumber: String,
    val originalInvoiceId: Long,
    val invoiceType: InvoiceType,         // SALE = مرتجع مبيعات، PURCHASE = مرتجع مشتريات
    val partyId: Long,                    // العميل أو المورد
    val date: Long = System.currentTimeMillis(),
    val totalAmount: Long,                // قيمة البضاعة المرتجعة
    val totalCost: Long = 0L,             // تكلفتها (لتصحيح الربح)
    val refundAmount: Long,               // ما دُفع نقداً من/إلى الصندوق
    val debtAdjustment: Long = 0L,        // ما خُصم من الدين بدل النقد
    val cashAccountId: Long,
    val notes: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
