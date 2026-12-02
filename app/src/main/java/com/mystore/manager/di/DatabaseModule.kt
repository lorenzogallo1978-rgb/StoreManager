package com.mystore.manager.di

import android.content.Context
import androidx.room.Room
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.Migrations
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addCallback(AppDatabase.SEED_CALLBACK)
            .addMigrations(*Migrations.ALL)
            .build()
    }

    @Provides fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()
    @Provides fun provideProductDao(db: AppDatabase): ProductDao = db.productDao()
    @Provides fun provideCustomerDao(db: AppDatabase): CustomerDao = db.customerDao()
    @Provides fun provideSupplierDao(db: AppDatabase): SupplierDao = db.supplierDao()
    @Provides fun provideCashDao(db: AppDatabase): CashDao = db.cashDao()
    @Provides fun provideSaleDao(db: AppDatabase): SaleDao = db.saleDao()
    @Provides fun providePurchaseDao(db: AppDatabase): PurchaseDao = db.purchaseDao()
    @Provides fun providePaymentDao(db: AppDatabase): PaymentDao = db.paymentDao()
    @Provides fun provideExpenseDao(db: AppDatabase): ExpenseDao = db.expenseDao()
    @Provides fun provideIncomeDao(db: AppDatabase): IncomeDao = db.incomeDao()
    @Provides fun provideStockMovementDao(db: AppDatabase): StockMovementDao = db.stockMovementDao()
    @Provides fun provideReturnDao(db: AppDatabase): ReturnDao = db.returnDao()
    @Provides fun provideAuditDao(db: AppDatabase): AuditDao = db.auditDao()
    @Provides fun provideSettingDao(db: AppDatabase): SettingDao = db.settingDao()
    @Provides fun provideReportDao(db: AppDatabase): ReportDao = db.reportDao()
}
