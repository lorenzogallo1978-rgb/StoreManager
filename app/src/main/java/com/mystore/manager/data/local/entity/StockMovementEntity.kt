package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** سجل كل حركة على مخزون منتج (بيع، شراء، مرتجع، تسوية). */
@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["date"]),
        Index(value = ["type", "refId"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val type: StockMovementType,
    val quantity: Long,                   // بالميلي: موجب للإدخال، سالب للإخراج
    val costPrice: Long,                  // تكلفة الوحدة وقت الحركة
    val refId: Long? = null,              // رقم الفاتورة المسبّبة
    val date: Long = System.currentTimeMillis(),
    val balanceAfter: Long,               // رصيد المخزون بعد الحركة (بالميلي)
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
