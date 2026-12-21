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
 * actual invoice). A "دفعة" is an outward disbursement by default (client feedback round 3: "الدفعة
 * بحركة الصندوق دفعة خارجة وليس الصندوق داخلة"), so [CashBoxSource.Deposit.signedCashAmount] flips its
 * sign when accumulating the ledger's running balance — a positive [amount] is cash leaving the box
 * ("خارج"); a negative amount is cash added to it ("داخل").
 */
@Entity(tableName = "deposits", indices = [Index("number", unique = true)])
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val date: Instant,
    val amount: Money,
    val referenceNumber: String?,
)
