package com.mystore.manager.di

import com.mystore.manager.data.repository.AuditRepositoryImpl
import com.mystore.manager.data.repository.CashRepositoryImpl
import com.mystore.manager.data.repository.CustomerRepositoryImpl
import com.mystore.manager.data.repository.ProductRepositoryImpl
import com.mystore.manager.data.repository.SupplierRepositoryImpl
import com.mystore.manager.domain.repository.AuditRepository
import com.mystore.manager.domain.repository.CashRepository
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.ProductRepository
import com.mystore.manager.domain.repository.SupplierRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindProductRepository(impl: ProductRepositoryImpl): ProductRepository

    @Binds
    @Singleton
    abstract fun bindCustomerRepository(impl: CustomerRepositoryImpl): CustomerRepository

    @Binds
    @Singleton
    abstract fun bindSupplierRepository(impl: SupplierRepositoryImpl): SupplierRepository

    @Binds
    @Singleton
    abstract fun bindCashRepository(impl: CashRepositoryImpl): CashRepository

    @Binds
    @Singleton
    abstract fun bindAuditRepository(impl: AuditRepositoryImpl): AuditRepository
}
