package com.hesham.pos.feature.sales

import android.content.Context
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.printing.PrintItemRow
import com.hesham.pos.core.printing.PrintLine
import com.hesham.pos.core.printing.ReceiptPrintDocument
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd

/**
 * Shared by InvoiceDetailScreen and InvoiceSuccessScreen — both print the same invoice, matching
 * Figma node 8:3 field-for-field.
 *
 * [includeItems] is the settings screen's "فاتورة"/"ايصال" toggle (node 1:1561 / 11:1230):
 * no second print layout exists anywhere in the file for a "receipt format" invoice, so this is
 * read as the same template with the item-line section included (فاتورة/full invoice) or omitted
 * (ايصال/receipt — totals only) — [ReceiptPrintDocument] already renders correctly with an empty
 * [items] list (Phase 6's receipts reuse that same path), so no new template was needed.
 */
fun buildInvoicePrintDocument(
    context: Context,
    invoice: SalesInvoiceEntity,
    customerName: String,
    lines: List<SalesInvoiceLineEntity>,
    items: Map<Long, ItemEntity>,
    includeItems: Boolean = true,
): ReceiptPrintDocument = ReceiptPrintDocument(
    title = context.getString(R.string.invoice_detail_title),
    headerLines = listOf(
        PrintLine(context.getString(R.string.invoice_detail_number_label), invoice.number),
        PrintLine(context.getString(R.string.invoice_detail_customer_label), customerName),
        PrintLine(context.getString(R.string.invoice_detail_date_label), invoice.date.formatDate()),
    ),
    items = if (!includeItems) emptyList() else lines.mapIndexed { index, line ->
        PrintItemRow(
            index = index + 1,
            name = items[line.itemId]?.name.orEmpty(),
            amount = line.lineTotalUsd.formatUsd(),
            // "×" (not a literal "x") — a Latin letter is strong-LTR and gets reordered oddly by
            // the bidi algorithm inside this RTL-paragraph line; the multiplication sign is a
            // neutral character and renders in the correct left-to-right numeric order.
            priceQty = "${line.unitPriceUsd.formatUsd()} × ${line.qty}",
        )
    },
    footerLines = listOf(
        PrintLine(context.getString(R.string.invoice_detail_total_usd), invoice.totalUsd.formatUsd()),
        PrintLine(context.getString(R.string.invoice_detail_cash_usd), invoice.paidUsdCash.formatUsd()),
        PrintLine(context.getString(R.string.invoice_detail_conversion_rate), invoice.conversionRate.amount.toPlainString()),
        PrintLine(context.getString(R.string.invoice_detail_cash_syp), invoice.paidSypCash.amount.toPlainString()),
        PrintLine(context.getString(R.string.payment_debt), invoice.debtUsd.formatUsd()),
        PrintLine(context.getString(R.string.invoice_detail_balance_after), invoice.balanceAfter.formatUsd(), highlight = true),
    ),
)
