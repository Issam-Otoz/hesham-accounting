package com.hesham.pos.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The client now has real production data in the field, so schema changes from here on must be
 * real, lossless Migrations — unlike versions 1-3 (pre-release, nothing to preserve yet), which
 * relied on [DatabaseModule]'s `fallbackToDestructiveMigration`.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sales_invoices ADD COLUMN discountUsd TEXT NOT NULL DEFAULT '0'")
    }
}

/** Display currency of invoices/receipts (Syrian-pound mode). Every existing document was dollars. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sales_invoices ADD COLUMN currency TEXT NOT NULL DEFAULT 'USD'")
        db.execSQL("ALTER TABLE receipts ADD COLUMN currency TEXT NOT NULL DEFAULT 'USD'")
    }
}
