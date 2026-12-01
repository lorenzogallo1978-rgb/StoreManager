package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** سجل كل حركة نقدية (داخل/خارج) على أي حساب صندوق. */
@Entity(
    tableName = "cash_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cashAccountId"]),
        Index(value = ["date"]),
        Index(value = ["source", "refId"])
    ]
)
data class CashTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cashAccountId: Long,
    val type: CashTransactionType,
    val source: CashSource,
    val refId: Long? = null,              // معرّف الفاتورة/المصروف/الدفعة المسبّبة
    val amount: Long,                     // موجب دائماً؛ الاتجاه يحدده type
    val date: Long = System.currentTimeMillis(),
    val balanceAfter: Long,               // رصيد الحساب بعد الحركة (للمطابقة والإقفال اليومي)
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
