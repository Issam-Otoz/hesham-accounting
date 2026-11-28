package com.hesham.pos.core.printing

/** One "label : value" line; [highlight] draws the value in the print-only red used for balances (Figma #ea1a2f). */
data class PrintLine(val label: String, val value: String, val highlight: Boolean = false)

/** A single sold/purchased line on a receipt-width document — mirrors Figma node 8:3's 3-part row shape. */
data class PrintItemRow(val index: Int, val name: String, val amount: String, val priceQty: String)

/**
 * Narrow receipt-width document — Figma node 8:3 ("فاتورة مبيعات" print layout), the only print
 * template that exists in the file. Used for both invoices and receipts: a receipt has no [items]
 * and fewer [footerLines]; the renderer simply skips a section when it's empty rather than needing
 * a second template.
 */
data class ReceiptPrintDocument(
    val title: String,
    val headerLines: List<PrintLine>,
    val items: List<PrintItemRow> = emptyList(),
    val footerLines: List<PrintLine> = emptyList(),
)

/**
 * Plain bordered table for Reports. No equivalent node exists anywhere in the Figma file for
 * printing a report — this is this phase's own reading of "print/send buttons live on all detail
 * screens" applied to a document type the designer never mocked up.
 */
data class TablePrintDocument(
    val title: String,
    val headerLines: List<PrintLine>,
    val columns: List<String>,
    val rows: List<List<String>>,
)
