package com.hesham.pos.feature.reports

import android.content.Context
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ReportEntity
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.printing.PrintLine
import com.hesham.pos.core.printing.TablePrintDocument
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd

/** Mirrors ReportDetailScreen's on-screen columns per type — see [TablePrintDocument]'s doc comment for why this isn't a receipt-width template. */
fun buildReportPrintDocument(context: Context, report: ReportEntity, uiState: ReportDetailUiState): TablePrintDocument {
    val all = context.getString(R.string.report_filter_all)
    val headerLines = buildList {
        add(PrintLine(context.getString(R.string.report_column_number), report.number))
        if (report.type != ReportType.DEBT) {
            if (report.type != ReportType.INVENTORY) {
                add(PrintLine(context.getString(R.string.customer_field_name), uiState.customerName ?: all))
            }
            add(PrintLine(context.getString(R.string.purchases_column_item), uiState.itemName ?: all))
            add(PrintLine(context.getString(R.string.items_column_category), uiState.categoryName ?: all))
            add(PrintLine(context.getString(R.string.report_start_date), uiState.startDate?.formatDate() ?: all))
            add(PrintLine(context.getString(R.string.report_end_date), uiState.endDate?.formatDate() ?: all))
        }
    }

    // Client: "بجداول التقارير بده يكون دائماً بسفل الصفحة جمع للأعمدة" — same totals row as the
    // on-screen table (see ReportDetailScreen), mirrored here for print/send.
    val totalLabel = context.getString(R.string.report_column_total_row)
    val (columns, rows, totalsRow) = when (report.type) {
        ReportType.SALES -> {
            val cols = listOf(
                context.getString(R.string.invoices_column_date),
                context.getString(R.string.invoices_column_invoice_number),
                context.getString(R.string.invoices_column_customer),
                context.getString(R.string.purchases_column_item),
                context.getString(R.string.invoice_line_column_qty),
                context.getString(R.string.invoice_line_column_price),
                context.getString(R.string.invoice_line_column_total),
            )
            val data = uiState.salesRows.map { row ->
                listOf(row.date.formatDate(), row.invoiceNumber, row.customerName, row.itemName, row.qty.formatQty(), row.unitPrice.formatUsd(), row.lineTotal.formatUsd())
            }
            val totals = listOf(
                totalLabel, "", "", "",
                uiState.salesRows.sumOf { it.qty }.formatQty(), "",
                uiState.salesRows.fold(Money.ZERO) { acc, r -> acc + r.lineTotal }.formatUsd(),
            )
            Triple(cols, data, totals)
        }
        ReportType.PROFIT -> {
            val cols = listOf(
                context.getString(R.string.invoices_column_date),
                context.getString(R.string.invoices_column_invoice_number),
                context.getString(R.string.invoices_column_customer),
                context.getString(R.string.purchases_column_item),
                context.getString(R.string.invoice_line_column_qty),
                context.getString(R.string.report_column_profit),
            )
            val data = uiState.salesRows.map { row ->
                listOf(row.date.formatDate(), row.invoiceNumber, row.customerName, row.itemName, row.qty.formatQty(), row.profit.formatUsd())
            }
            val totals = listOf(
                totalLabel, "", "", "",
                uiState.salesRows.sumOf { it.qty }.formatQty(),
                uiState.salesRows.fold(Money.ZERO) { acc, r -> acc + r.profit }.formatUsd(),
            )
            Triple(cols, data, totals)
        }
        ReportType.INVENTORY -> {
            val cols = listOf(
                context.getString(R.string.items_column_code),
                context.getString(R.string.purchases_column_item),
                context.getString(R.string.items_column_category),
                context.getString(R.string.items_column_qty),
                context.getString(R.string.items_column_avg_cost),
                context.getString(R.string.items_column_total),
            )
            val data = uiState.inventoryRows.map { row ->
                listOf(row.itemCode, row.itemName, row.categoryName, row.qtyOnHand.formatQty(), row.avgCost.formatUsd(), row.totalCost.formatUsd())
            }
            val totals = listOf(
                totalLabel, "", "",
                uiState.inventoryRows.sumOf { it.qtyOnHand }.formatQty(), "",
                uiState.inventoryRows.fold(Money.ZERO) { acc, r -> acc + r.totalCost }.formatUsd(),
            )
            Triple(cols, data, totals)
        }
        ReportType.DEBT -> {
            val cols = listOf(
                context.getString(R.string.customers_column_code),
                context.getString(R.string.customer_field_name),
                context.getString(R.string.report_column_debt),
            )
            val data = uiState.debtRows.map { row -> listOf(row.customerCode, row.customerName, row.debt.formatUsd()) }
            val totals = listOf(totalLabel, "", uiState.debtRows.fold(Money.ZERO) { acc, r -> acc + r.debt }.formatUsd())
            Triple(cols, data, totals)
        }
    }

    return TablePrintDocument(
        title = context.getString(reportDetailTitle(report.type)),
        headerLines = headerLines,
        columns = columns,
        rows = rows,
        totalsRow = totalsRow,
    )
}
