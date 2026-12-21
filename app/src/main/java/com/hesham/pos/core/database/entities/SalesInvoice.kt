package com.hesham.pos.core.database.entities

import com.hesham.pos.core.domain.PaymentCurrency
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/** Number format "INV{YY}-{MM}{NNNN}". paidUsdCash/paidSypCash/debtUsd come from PaymentSplitter.
 * [totalUsd] is always the gross sum of line totals, unaffected by [discountUsd] — the amount
 * actually split between paidUsdCash/paidSypCash/debtUsd is (totalUsd - discountUsd). */
@Entity(
    tableName = "sales_invoices",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("customerId"), Index("number", unique = true)],
)
data class SalesInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val customerId: Long,
    val date: Instant,
    val conversionRate: Money,
    val totalUsd: Money,
    val paidUsdCash: Money,
    val paidSypCash: Money,
    val debtUsd: Money,
    val balanceAfter: Money,
    val discountUsd: Money = Money.ZERO,
    /** Display currency only — see [PaymentCurrency]. Every amount above is still in dollars. */
    val currency: PaymentCurrency = PaymentCurrency.USD,
)

@Entity(
    tableName = "sales_invoice_lines",
    foreignKeys = [
        ForeignKey(
            entity = SalesInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("invoiceId"), Index("itemId")],
)
data class SalesInvoiceLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val itemId: Long,
    val qty: Int,
    val unitPriceUsd: Money,
    val lineTotalUsd: Money,
)
