package com.hesham.pos.feature.sales

import com.hesham.pos.core.ui.formatSyp
import com.hesham.pos.core.ui.formatFor
import com.hesham.pos.core.domain.PaymentCurrency
import android.content.Context
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.printing.PrintItemRow
import com.hesham.pos.core.printing.PrintLine
import com.hesham.pos.core.printing.ReceiptPrintDocument
import com.hesham.pos.core.printing.TablePrintDocument
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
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
            amount = invoice.amount(line.lineTotalUsd),
            // "×" (not a literal "x") — a Latin letter is strong-LTR and gets reordered oddly by
            // the bidi algorithm inside this RTL-paragraph line; the multiplication sign is a
            // neutral character and renders in the correct left-to-right numeric order.
            // Client (photo of a real printed receipt showing "1 × 20" and "4 × 2"): nothing says
            // which number is the price and which the quantity — "add $ behind the price". "$"
            // directly after the digits is bidi-attached to the number, so it stays "20$" and
            // travels with the price to whichever side the RTL line puts it.
            priceQty = "${invoice.amount(line.unitPriceUsd)}${invoice.currencySymbol(context)} × ${line.qty.formatQty()}",
        )
    },
    footerLines = buildInvoiceFooterLines(context, invoice),
)

/**
 * Client: "إرسال" must use the real table/A4-style layout (columns: الرقم|القطعة|السعر|العدد|الإجمالي,
 * matching InvoiceDetailScreen's own on-screen `DataTable`) instead of the narrow receipt-width
 * template طباعة uses — the two were previously rendering through the exact same bitmap.
 */
fun buildInvoiceTablePrintDocument(
    context: Context,
    invoice: SalesInvoiceEntity,
    customerName: String,
    lines: List<SalesInvoiceLineEntity>,
    items: Map<Long, ItemEntity>,
): TablePrintDocument = TablePrintDocument(
    title = context.getString(R.string.invoice_detail_title),
    headerLines = listOf(
        PrintLine(context.getString(R.string.invoice_detail_number_label), invoice.number),
        PrintLine(context.getString(R.string.invoice_detail_customer_label), customerName),
        PrintLine(context.getString(R.string.invoice_detail_date_label), invoice.date.formatDate()),
    ),
    columns = listOf(
        context.getString(R.string.invoice_line_column_number),
        context.getString(R.string.invoice_line_column_item),
        context.getString(R.string.invoice_line_column_price),
        context.getString(R.string.invoice_line_column_qty),
        context.getString(R.string.invoice_line_column_total),
    ),
    columnWeights = listOf(0.5f, 2.2f, 1.2f, 0.8f, 1.2f),
    rows = lines.mapIndexed { index, line ->
        listOf(
            "${index + 1}",
            items[line.itemId]?.name.orEmpty(),
            invoice.amount(line.unitPriceUsd),
            line.qty.formatQty(),
            invoice.amount(line.lineTotalUsd),
        )
    },
    footerLines = buildInvoiceFooterLines(context, invoice),
)

/** Shared by both print layouts — client: the discount must appear on the printed invoice too,
 * right under the gross total, only when one was actually applied. */
private fun buildInvoiceFooterLines(context: Context, invoice: SalesInvoiceEntity): List<PrintLine> = buildList {
    val sypMode = invoice.isSypMode
    val unit = context.getString(R.string.currency_syp_suffix)
    add(PrintLine(context.getString(if (sypMode) R.string.invoice_detail_total_syp else R.string.invoice_detail_total_usd), invoice.amountWithUnit(invoice.totalUsd, unit)))
    if (invoice.discountUsd > Money.ZERO) {
        add(PrintLine(context.getString(R.string.payment_discount), invoice.amountWithUnit(invoice.discountUsd, unit)))
        add(PrintLine(context.getString(R.string.payment_total_after_discount), invoice.amountWithUnit(invoice.totalUsd - invoice.discountUsd, unit)))
    }
    // Pounds invoice: the customer must not see a dollar figure anywhere on it (client), so no
    // dollar-cash line and no rate — every remaining amount is in pounds.
    if (!sypMode) {
        add(PrintLine(context.getString(R.string.invoice_detail_cash_usd), invoice.paidUsdCash.formatUsd()))
        add(PrintLine(context.getString(R.string.invoice_detail_conversion_rate), invoice.conversionRate.formatUsd()))
    }
    // Pounds invoice: just "نقداً" — the amount already says "ليرة سورية" (client).
    add(PrintLine(context.getString(if (sypMode) R.string.invoice_detail_cash else R.string.invoice_detail_cash_syp), if (sypMode) "${invoice.paidSypCash.formatSyp()} $unit" else invoice.paidSypCash.formatUsd()))
    add(PrintLine(context.getString(R.string.payment_debt), invoice.amountWithUnit(invoice.debtUsd, unit)))
    add(PrintLine(context.getString(R.string.invoice_detail_balance_after), invoice.amountWithUnit(invoice.balanceAfter, unit), highlight = true))
}

val SalesInvoiceEntity.isSypMode: Boolean get() = currency == PaymentCurrency.SYP && conversionRate > Money.ZERO

/** A stored dollar amount on this invoice as the customer sees it (pounds for a pounds invoice). */
fun SalesInvoiceEntity.amount(usd: Money): String = usd.formatFor(currency, conversionRate)

/**
 * Client: a pounds invoice says "مجموع الفاتورة" (not "...بالسوري") and writes "ليرة سورية" after
 * the amount instead — [unit] is that suffix; dollar invoices are unchanged.
 */
fun SalesInvoiceEntity.amountWithUnit(usd: Money, unit: String): String =
    if (isSypMode) "${amount(usd)} $unit" else amount(usd)

/** Unit marker after the price in "price × qty": "$" (client request), or the pounds sign. */
private fun SalesInvoiceEntity.currencySymbol(context: Context): String =
    if (isSypMode) " " + context.getString(R.string.currency_syp_suffix) else "$"
