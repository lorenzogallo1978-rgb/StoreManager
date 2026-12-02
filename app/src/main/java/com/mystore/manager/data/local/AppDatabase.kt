package com.mystore.manager.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mystore.manager.data.local.dao.AuditDao
import com.mystore.manager.data.local.dao.CashDao
import com.mystore.manager.data.local.dao.CategoryDao
import com.mystore.manager.data.local.dao.CustomerDao
import com.mystore.manager.data.local.dao.ExpenseDao
import com.mystore.manager.data.local.dao.IncomeDao
import com.mystore.manager.data.local.dao.PaymentDao
import com.mystore.manager.data.local.dao.ProductDao
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.ReportDao
import com.mystore.manager.data.local.dao.ReturnDao
import com.mystore.manager.data.local.dao.SaleDao
import com.mystore.manager.data.local.dao.SettingDao
import com.mystore.manager.data.local.dao.StockMovementDao
import com.mystore.manager.data.local.dao.SupplierDao
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CategoryEntity
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.ExpenseCategoryEntity
import com.mystore.manager.data.local.entity.ExpenseEntity
import com.mystore.manager.data.local.entity.IncomeEntity
import com.mystore.manager.data.local.entity.PaymentEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.data.local.entity.PurchaseInvoiceEntity
import com.mystore.manager.data.local.entity.PurchaseItemEntity
import com.mystore.manager.data.local.entity.ReturnInvoiceEntity
import com.mystore.manager.data.local.entity.ReturnItemEntity
import com.mystore.manager.data.local.entity.SaleInvoiceEntity
import com.mystore.manager.data.local.entity.SaleItemEntity
import com.mystore.manager.data.local.entity.SettingEntity
import com.mystore.manager.data.local.entity.StockMovementEntity
import com.mystore.manager.data.local.entity.SupplierEntity

@Database(
    entities = [
        CategoryEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        CashAccountEntity::class,
        SaleInvoiceEntity::class,
        SaleItemEntity::class,
        PurchaseInvoiceEntity::class,
        PurchaseItemEntity::class,
        PaymentEntity::class,
        ExpenseCategoryEntity::class,
        ExpenseEntity::class,
        IncomeEntity::class,
        CashTransactionEntity::class,
        StockMovementEntity::class,
        ReturnInvoiceEntity::class,
        ReturnItemEntity::class,
        AuditLogEntity::class,
        SettingEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun cashDao(): CashDao
    abstract fun saleDao(): SaleDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun incomeDao(): IncomeDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun returnDao(): ReturnDao
    abstract fun auditDao(): AuditDao
    abstract fun settingDao(): SettingDao
    abstract fun reportDao(): ReportDao

    companion object {
        const val DATABASE_NAME = "store_manager.db"

        val SEED_CALLBACK: Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                DatabaseSeeder.seed(db)
            }
        }
    }
}
