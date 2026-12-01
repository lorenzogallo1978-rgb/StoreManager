package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleInvoiceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["saleInvoiceId"]),
        Index(value = ["productId"])
    ]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleInvoiceId: Long,
    val productId: Long,
    val productName: String,              // نحفظ الاسم وقت البيع (لو تغيّر لاحقاً)
    val unit: String = "قطعة",
    val unitPrice: Long,                  // سعر بيع الوحدة
    val costPrice: Long,                  // تكلفة الوحدة وقت البيع (لحساب الربح بدقة)
    val quantity: Long,                   // بالميلي
    val subtotal: Long,                   // unitPrice × quantity ÷ 1000
    val discountAmount: Long = 0L,        // خصم على الصنف
    val totalAmount: Long,                // subtotal - discountAmount
    val returnedQuantity: Long = 0L       // الكمية المرتجعة من هذا السطر (بالميلي)
)
