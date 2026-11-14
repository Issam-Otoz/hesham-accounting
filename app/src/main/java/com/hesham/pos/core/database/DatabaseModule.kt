package com.hesham.pos.core.database

import android.content.Context
import androidx.room.Room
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
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "hesham.db").build()

    @Provides
    fun provideCustomerDao(database: AppDatabase) = database.customerDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase) = database.categoryDao()

    @Provides
    fun provideItemDao(database: AppDatabase) = database.itemDao()

    @Provides
    fun provideSalesInvoiceDao(database: AppDatabase) = database.salesInvoiceDao()

    @Provides
    fun provideReceiptDao(database: AppDatabase) = database.receiptDao()

    @Provides
    fun providePurchaseInvoiceDao(database: AppDatabase) = database.purchaseInvoiceDao()

    @Provides
    fun provideReportDao(database: AppDatabase) = database.reportDao()

    @Provides
    fun provideDocumentSequenceDao(database: AppDatabase) = database.documentSequenceDao()

    @Provides
    fun provideEntityCodeSequenceDao(database: AppDatabase) = database.entityCodeSequenceDao()
}
