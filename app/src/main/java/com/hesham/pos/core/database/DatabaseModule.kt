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
        // Versions 1-3 were pre-release (nothing to preserve, destructive fallback was fine). The
        // client now has real production data, so 3->4 uses a real Migration; the destructive
        // fallback stays only as a safety net for any other unexpected version jump.
        Room.databaseBuilder(context, AppDatabase::class.java, "hesham.db")
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
            .fallbackToDestructiveMigration(true)
            .build()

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

    @Provides
    fun provideDepositDao(database: AppDatabase) = database.depositDao()
}
