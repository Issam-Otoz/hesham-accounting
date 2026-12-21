package com.hesham.pos.feature.customers

import com.hesham.pos.feature.receipts.totalUsd
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant

/** One row of a customer statement: a sales invoice (debt+) or a receipt (debt-). */
sealed interface StatementEntry {
    val date: Instant
    val number: String
    val amount: Money
    val balanceAfter: Money

    data class InvoiceEntry(val invoice: SalesInvoiceEntity) : StatementEntry {
        override val date get() = invoice.date
        override val number get() = invoice.number
        override val amount get() = invoice.totalUsd
        override val balanceAfter get() = invoice.balanceAfter
    }

    data class ReceiptEntry(val receipt: ReceiptEntity) : StatementEntry {
        override val date get() = receipt.date
        override val number get() = receipt.number
        // The whole amount credited, pounds part included (it used to show only the dollar-cash
        // part, so a receipt paid in pounds appeared on the statement as 0).
        override val amount get() = receipt.totalUsd
        override val balanceAfter get() = receipt.balanceAfter
    }
}
