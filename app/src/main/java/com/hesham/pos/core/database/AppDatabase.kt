package com.hesham.pos.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.hesham.pos.core.database.converters.InstantConverters
import com.hesham.pos.core.database.converters.MoneyConverters
import com.hesham.pos.core.database.converters.ReportTypeConverters
import com.hesham.pos.core.database.dao.CategoryDao
import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.DepositDao
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.EntityCodeSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.dao.ReportDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.core.database.entities.DocumentSequenceEntity
import com.hesham.pos.core.database.entities.EntityCodeSequenceEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.PurchaseInvoiceEntity
import com.hesham.pos.core.database.entities.PurchaseLineEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.ReportEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity

@Database(
    entities = [
        CustomerEntity::class,
        CategoryEntity::class,
        ItemEntity::class,
        SalesInvoiceEntity::class,
        SalesInvoiceLineEntity::class,
        ReceiptEntity::class,
        PurchaseInvoiceEntity::class,
        PurchaseLineEntity::class,
        ReportEntity::class,
        DocumentSequenceEntity::class,
        EntityCodeSequenceEntity::class,
        DepositEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(MoneyConverters::class, InstantConverters::class, ReportTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun salesInvoiceDao(): SalesInvoiceDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun purchaseInvoiceDao(): PurchaseInvoiceDao
    abstract fun reportDao(): ReportDao
    abstract fun documentSequenceDao(): DocumentSequenceDao
    abstract fun entityCodeSequenceDao(): EntityCodeSequenceDao
    abstract fun depositDao(): DepositDao
}
