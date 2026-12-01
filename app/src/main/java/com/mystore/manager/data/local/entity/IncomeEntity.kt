package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** مدخولات أخرى غير المبيعات (مثل: إيجار محل ثانٍ، عمولات...). */
@Entity(
    tableName = "incomes",
    foreignKeys = [
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cashAccountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["cashAccountId"]),
        Index(value = ["date"])
    ]
)
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Long,
    val date: Long = System.currentTimeMillis(),
    val cashAccountId: Long,
    val notes: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
