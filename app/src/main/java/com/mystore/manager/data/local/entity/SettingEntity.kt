package com.mystore.manager.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * إعدادات تُخزَّن داخل قاعدة البيانات (مثل آخر رقم فاتورة)
 * حتى تُنقل مع النسخة الاحتياطية. الإعدادات العامة في DataStore.
 */
@Entity(tableName = "app_settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)
