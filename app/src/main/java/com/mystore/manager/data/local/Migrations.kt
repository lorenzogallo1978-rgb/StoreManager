package com.mystore.manager.data.local

import androidx.room.migration.Migration

/**
 * سجل ترحيلات قاعدة البيانات (Room Migrations).
 * حالياً قاعدة البيانات في الإصدار 1، وعند أي تعديل مستقبلي نضيف MIGRATION_1_2 هنا
 * للحفاظ على بيانات المحل دون فقدانها.
 */
object Migrations {
    val ALL: Array<Migration> = emptyArray()
}
