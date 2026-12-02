package com.hesham.pos.feature.cashbox

import android.content.Context
import com.hesham.pos.R
import com.hesham.pos.core.printing.TablePrintDocument
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd

/** Mirrors [CashBoxListScreen]'s on-screen columns — see [TablePrintDocument]'s doc comment for why this isn't a receipt-width template. */
fun buildCashBoxPrintDocument(context: Context, rows: List<CashBoxMovementRow>): TablePrintDocument {
    val columns = listOf(
        context.getString(R.string.cash_box_column_doc_number),
        context.getString(R.string.cash_box_column_date),
        context.getString(R.string.cash_box_column_type),
        context.getString(R.string.cash_box_column_amount),
        context.getString(R.string.cash_box_column_balance),
    )
    val data = rows.map { row ->
        listOf(
            row.source.documentNumber,
            row.source.date.formatDate(),
            context.getString(row.source.typeLabel()),
            row.source.cashAmount.formatUsd(),
            row.balanceAfter.formatUsd(),
        )
    }
    return TablePrintDocument(
        title = context.getString(R.string.cash_box_title),
        headerLines = emptyList(),
        columns = columns,
        rows = data,
    )
}

internal fun CashBoxSource.typeLabel(): Int = when (this) {
    is CashBoxSource.Deposit -> R.string.cash_box_type_deposit
    is CashBoxSource.SalesInvoice -> R.string.cash_box_type_sales_invoice
    is CashBoxSource.Receipt -> R.string.cash_box_type_receipt
}
