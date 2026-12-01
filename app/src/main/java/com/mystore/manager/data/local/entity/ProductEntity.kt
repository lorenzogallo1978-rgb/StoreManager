package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["categoryId"]),
        Index(value = ["name"])
    ]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val barcode: String? = null,          // null مسموح (الفهرس الفريد يتجاهل null)
    val categoryId: Long = 1L,            // التصنيف الافتراضي "عام"
    val unit: ProductUnit = ProductUnit.PIECE,
    val buyPrice: Long = 0L,              // تكلفة الوحدة (متوسط مرجح) بالليرة
    val sellPrice: Long = 0L,             // سعر البيع المفرد بالليرة
    val wholesalePrice: Long = 0L,        // سعر الجملة بالليرة (0 = غير محدد)
    val stockQuantity: Long = 0L,         // بالميلي (1000 = قطعة واحدة)
    val minAlertQuantity: Long = 5000L,   // حد التنبيه بالميلي (5 قطع)
    val imagePath: String? = null,
    val notes: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
