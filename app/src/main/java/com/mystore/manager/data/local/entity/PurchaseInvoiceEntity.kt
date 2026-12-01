package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "purchase_invoices",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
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
        Index(value = ["supplierId"]),
        Index(value = ["cashAccountId"]),
        Index(value = ["date"]),
        Index(value = ["paymentStatus"]),
        Index(value = ["dueDate"])
    ]
)
data class PurchaseInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val supplierId: Long,
    val supplierInvoiceRef: String = "",  // رقم فاتورة المورد الورقية (اختياري)
    val date: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val subtotal: Long = 0L,
    val discountAmount: Long = 0L,
    val shippingCost: Long = 0L,          // مصاريف النقل
    val totalAmount: Long = 0L,           // subtotal - discount + shipping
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
