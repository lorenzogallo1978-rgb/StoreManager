package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** سجل العمليات (من فعل ماذا ومتى) — لا يُحذف أبداً إلا بالتنظيف الدوري. */
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["entityName"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,                   // إضافة / تعديل / حذف / دفعة / تسوية...
    val entityName: String,               // المنتجات / الفواتير / العملاء...
    val entityId: Long? = null,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)
