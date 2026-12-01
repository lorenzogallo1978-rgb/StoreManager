package com.mystore.manager.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * زرع البيانات الأولية عند أول إنشاء لقاعدة البيانات:
 *  - تصنيف "عام" (id = 1)
 *  - زبون نقدي (id = 1)
 *  - الصندوق الرئيسي (id = 1، افتراضي)
 *  - تصنيفات مصروفات شائعة
 *  - عدّادات ترقيم الفواتير
 */
object DatabaseSeeder {

    const val DEFAULT_CATEGORY_ID = 1L
    const val CASH_CUSTOMER_ID = 1L
    const val DEFAULT_CASH_ACCOUNT_ID = 1L

    fun seed(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        // 1) تصنيف المنتجات الافتراضي
        db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
            put("id", DEFAULT_CATEGORY_ID)
            put("name", "عام")
            put("colorHex", "#00695C")
            put("isDeleted", 0)
            put("createdAt", now)
            put("updatedAt", now)
        })

        // 2) الزبون النقدي
        db.insert("customers", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
            put("id", CASH_CUSTOMER_ID)
            put("name", "زبون نقدي")
            put("phone", "")
            put("address", "")
            put("notes", "حساب المبيعات النقدية المباشرة")
            put("creditLimit", 0L)
            put("currentBalance", 0L)
            put("isDeleted", 0)
            put("createdAt", now)
            put("updatedAt", now)
        })

        // 3) الصندوق النقدي الرئيسي
        db.insert("cash_accounts", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
            put("id", DEFAULT_CASH_ACCOUNT_ID)
            put("name", "الصندوق الرئيسي")
            put("type", "CASH")
            put("balance", 0L)
            put("isDefault", 1)
            put("isDeleted", 0)
            put("createdAt", now)
            put("updatedAt", now)
        })

        // 4) تصنيفات المصروفات
        val expenseCategories = listOf(
            "إيجار", "كهرباء", "ماء", "إنترنت واتصالات",
            "نقل وشحن", "رواتب", "صيانة", "ضيافة ونظافة", "أخرى"
        )
        expenseCategories.forEachIndexed { index, name ->
            db.insert("expense_categories", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
                put("id", (index + 1).toLong())
                put("name", name)
                put("isDeleted", 0)
                put("createdAt", now)
            })
        }

        // 5) عدّادات الترقيم (تُستخدم لتوليد INV-0001 وهكذا)
        val counters = mapOf(
            "counter_sale" to "0",
            "counter_purchase" to "0",
            "counter_payment" to "0",
            "counter_return" to "0"
        )
        counters.forEach { (key, value) ->
            db.insert("app_settings", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
                put("key", key)
                put("value", value)
            })
        }
    }
}
