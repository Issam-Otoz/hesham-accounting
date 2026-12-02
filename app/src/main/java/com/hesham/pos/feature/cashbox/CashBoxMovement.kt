package com.hesham.pos.feature.cashbox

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
    val cashAmount: Money

    data class Deposit(val deposit: DepositEntity) : CashBoxSource {
        override val date get() = deposit.date
        override val documentNumber get() = deposit.number
        override val cashAmount get() = deposit.amount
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
        override val cashAmount get() = receipt.amountUsd
    }
}

/** One row of the cash box ledger, oldest first, with its running balance. */
data class CashBoxMovementRow(val source: CashBoxSource, val balanceAfter: Money)
