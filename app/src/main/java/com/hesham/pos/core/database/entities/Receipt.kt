package com.hesham.pos.core.database.entities

import com.hesham.pos.core.domain.PaymentCurrency
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/** Number format "RI{YY}-{MM}{NNNN}". Amount is entered in USD; amountSyp is derived via conversionRate. */
@Entity(
    tableName = "receipts",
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
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val customerId: Long,
    val date: Instant,
    val amountUsd: Money,
    val conversionRate: Money,
    val amountSyp: Money,
    val balanceAfter: Money,
    /** Display currency only — see [PaymentCurrency]. A SYP receipt has amountUsd = 0. */
    val currency: PaymentCurrency = PaymentCurrency.USD,
)
