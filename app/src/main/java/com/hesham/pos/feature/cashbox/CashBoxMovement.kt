package com.hesham.pos.feature.cashbox

import com.hesham.pos.feature.receipts.totalUsd
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant

/**
 * One source feeding the cash box ledger. Designer note (Figma): "here are the added deposits and
 * the sales invoices; the balance increases/decreases according to them" — originally exactly these
 * two document types (a sale's debt portion doesn't affect it; only its cash portion does). Client
 * feedback round 3 asked for receipts (سندات القبض) to feed the ledger too, since a customer settling
 * their debt is also cash coming into the register — a receipt's full amount is always cash (unlike
 * an invoice, a receipt has no debt/credit split), so its entire [amountUsd] counts.
 */
sealed interface CashBoxSource {
    val date: Instant
    val documentNumber: String

    /** Displayed magnitude in the "قيمة المستند" column — always positive, regardless of direction. */
    val cashAmount: Money

    /**
     * Signed contribution to the running "الصندوق بعد الحركة" balance. Equal to [cashAmount] except
     * for [Deposit]: client feedback round 3 corrected that a "دفعة" document here represents a
     * disbursement OUT of the cash box (an expense/payment), not money placed into the register —
     * ("الدفعة بحركة الصندوق دفعة خارجة وليس الصندوق داخلة") — so it subtracts from the running total.
     */
    val signedCashAmount: Money get() = cashAmount

    data class Deposit(val deposit: DepositEntity) : CashBoxSource {
        override val date get() = deposit.date
        override val documentNumber get() = deposit.number
        override val cashAmount get() = deposit.amount
        override val signedCashAmount get() = Money.ZERO - deposit.amount
    }

    data class SalesInvoice(val invoice: SalesInvoiceEntity) : CashBoxSource {
        override val date get() = invoice.date
        override val documentNumber get() = invoice.number

        // Guard against conversionRate == 0: legitimate whenever paidSypCash itself is zero (Money.div
        // disallows dividing by zero regardless of the numerator).
        override val cashAmount: Money
            get() = invoice.paidUsdCash + if (invoice.paidSypCash > Money.ZERO) invoice.paidSypCash / invoice.conversionRate else Money.ZERO
    }

    data class Receipt(val receipt: ReceiptEntity) : CashBoxSource {
        override val date get() = receipt.date
        override val documentNumber get() = receipt.number
        // Dollar cash plus the pounds (at the receipt's rate), like an invoice's cash part above —
        // a receipt paid in pounds used to add nothing to the cash box.
        override val cashAmount get() = receipt.totalUsd
    }
}

/** One row of the cash box ledger, oldest first, with its running balance. */
data class CashBoxMovementRow(val source: CashBoxSource, val balanceAfter: Money)
