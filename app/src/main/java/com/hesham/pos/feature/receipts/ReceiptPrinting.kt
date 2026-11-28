package com.hesham.pos.feature.receipts

import android.content.Context
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.printing.PrintLine
import com.hesham.pos.core.printing.ReceiptPrintDocument
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd

/**
 * Shared by ReceiptDetailScreen and ReceiptSuccessScreen. No dedicated receipt print layout exists
 * in the Figma file (only node 8:3, the invoice's) — this reuses that same receipt-width template
 * with the on-screen receipt-detail labels and no item rows, a judgment call, not a reproduced design.
 */
fun buildReceiptPrintDocument(context: Context, receipt: ReceiptEntity, customerName: String): ReceiptPrintDocument = ReceiptPrintDocument(
    title = context.getString(R.string.receipt_detail_title),
    headerLines = listOf(
        PrintLine(context.getString(R.string.receipt_detail_number_label), receipt.number),
        PrintLine(context.getString(R.string.receipt_detail_customer_label), customerName),
        PrintLine(context.getString(R.string.receipt_detail_date_label), receipt.date.formatDate()),
    ),
    footerLines = listOf(
        PrintLine(context.getString(R.string.receipt_detail_amount_usd), receipt.amountUsd.formatUsd()),
        PrintLine(context.getString(R.string.receipt_detail_conversion_rate), receipt.conversionRate.amount.toPlainString()),
        PrintLine(context.getString(R.string.receipt_detail_amount_syp), receipt.amountSyp.amount.toPlainString()),
        PrintLine(context.getString(R.string.receipt_detail_balance_after), receipt.balanceAfter.formatUsd(), highlight = true),
    ),
)
