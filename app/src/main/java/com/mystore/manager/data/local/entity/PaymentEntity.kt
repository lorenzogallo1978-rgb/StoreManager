package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * دفعة من عميل (تحصيل دين) أو دفعة لمورد (سداد دين).
 * قد ترتبط بفاتورة محددة (invoiceId) أو تكون على الحساب العام (invoiceId = null).
 */
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["paymentNumber"], unique = true),
        Index(value = ["cashAccountId"]),
        Index(value = ["partyId", "partyType"]),
        Index(value = ["invoiceId", "invoiceType"]),
        Index(value = ["date"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentNumber: String,
    val partyType: PartyType,
    val partyId: Long,
    val invoiceId: Long? = null,
    val invoiceType: InvoiceType = InvoiceType.GENERAL,
    val amount: Long,
    val date: Long = System.currentTimeMillis(),
    val cashAccountId: Long,
    val notes: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
