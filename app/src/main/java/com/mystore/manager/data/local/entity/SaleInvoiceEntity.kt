package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sale_invoices",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["cashAccountId"]),
        Index(value = ["date"]),
        Index(value = ["paymentStatus"]),
        Index(value = ["dueDate"])
    ]
)
data class SaleInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val customerId: Long,
    val date: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,            // تاريخ استحقاق الدين
    val subtotal: Long = 0L,              // مجموع الأصناف بعد خصوم الأصناف
    val discountAmount: Long = 0L,        // خصم على الفاتورة
    val taxRate: Double = 0.0,            // نسبة الضريبة
    val taxAmount: Long = 0L,
    val totalAmount: Long = 0L,           // subtotal - discount + tax
    val totalCost: Long = 0L,             // تكلفة البضاعة في الفاتورة (لحساب الربح)
    val paidAmount: Long = 0L,
    val remainingAmount: Long = 0L,
    val paymentType: PaymentType = PaymentType.CASH,
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val cashAccountId: Long,
    val notes: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
