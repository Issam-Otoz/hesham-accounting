package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/**
 * A manual cash-box movement ("دفعة") — number format "DEP{YY}-{MM}{NNNN}". [referenceNumber] is a
 * free-text optional field (designer note: "رقم الفاتورة انا بضيفه وممكن اتركه فاضي" — the user
 * types it themselves and can leave it blank; it's not an auto-generated/validated reference to an
 * actual invoice). Positive [amount] is cash added to the box; a negative amount records a withdrawal.
 */
@Entity(tableName = "deposits", indices = [Index("number", unique = true)])
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val date: Instant,
    val amount: Money,
    val referenceNumber: String?,
)
