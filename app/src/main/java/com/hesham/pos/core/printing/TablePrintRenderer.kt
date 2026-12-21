package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.Spannable
import android.text.SpannableString
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.core.content.res.ResourcesCompat
import com.hesham.pos.R
import kotlin.math.max

/**
 * Renders a [TablePrintDocument] (Reports) as a plain bordered table — no Figma print layout exists
 * for reports (see [TablePrintDocument]'s doc comment), so this is a generic, honest rendering of
 * the on-screen columns rather than an attempt to fit report data into the receipt-width invoice
 * template it was never designed for.
 */
object TablePrintRenderer {

    private const val COLOR_HEADER_BG = 0x3B7294EA // matches theme LabelPillBackground
    private const val COLOR_RED = 0xFFEA1A2F.toInt() // highlighted footer value — matches ReceiptPrintRenderer
    private const val MIN_COLUMN_WIDTH = 160
    private const val PADDING = 12
    private const val NARROW_PADDING = 4
    private const val NARROW_SIDE_MARGIN = 4

    /**
     * [fitWidth] is for a receipt printer: the table is re-flowed into exactly that many pixels
     * (columns share the width by weight, cell text wraps) with the fonts left at full size.
     * Without it the table takes its natural width — right for A4 / PDF sharing, but several
     * times wider than an 80mm print head, where scaling it down would make the text unreadable.
     */
    fun render(context: Context, doc: TablePrintDocument, fitWidth: Int? = null): Bitmap {
        val typeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        // Client: "بالفاتورة المرسلة التنسيق لإنه عربي غلط... لازم يكون من اليمين لليسار" — doc.columns
        // is defined logical-first (matching the on-screen DataTable's own column order), and Compose's
        // RTL layout direction mirrors that onto the screen so the first column lands on the right.
        // This raw Canvas renderer has no such mirroring: it draws in literal left-to-right pixel
        // order, so without reversing here the printed/sent table came out backwards. Reversing both
        // the columns and each row's cells restores the correct right-to-left reading order.
        val columns = doc.columns.asReversed()
        val rows = doc.rows.map { it.asReversed() }
        val totalsRowCells = doc.totalsRow?.asReversed()
        val allRows = if (totalsRowCells != null) rows + listOf(totalsRowCells) else rows
        // Mirrors the on-screen table's weighted columns (e.g. the item-name column needs much
        // more room than a qty/price number) instead of forcing every column to the same width.
        val weights = doc.columnWeights.asReversed()
        val padding = if (fitWidth != null) NARROW_PADDING else PADDING
        val columnWidths = if (fitWidth != null) {
            val available = fitWidth - 2 * NARROW_SIDE_MARGIN
            val weightSum = weights.sum()
            weights.map { (available * it / weightSum).toInt() }
        } else {
            weights.map { (MIN_COLUMN_WIDTH * it).toInt() }
        }
        val tableWidth = columnWidths.sum()
        val canvasWidth = fitWidth ?: max(tableWidth, 600)
        val margin = 24

        val titlePaint = textPaint(26f, typeface, bold = true)
        val headerLinePaint = textPaint(16f, typeface)
        val cellPaint = textPaint(15f, typeface)
        val headerCellPaint = textPaint(15f, typeface, bold = true)
        val footerLinePaint = textPaint(16f, typeface, bold = true)

        // Measured with the same width used for the actual draw pass below (full canvasWidth) —
        // measuring and drawing against different widths could wrap text differently and allocate
        // a bitmap too short for what's actually drawn.
        var y = margin
        y += measureCentered(doc.title, titlePaint, canvasWidth) + 16
        doc.headerLines.forEach { line ->
            y += measureCentered("${line.label} :  ${line.value}", headerLinePaint, canvasWidth) + 6
        }
        y += 16

        val tableLeft = (canvasWidth - tableWidth) / 2
        val headerRowHeight = cellHeight(columns, headerCellPaint, columnWidths, padding)
        val rowHeights = allRows.mapIndexed { index, row ->
            val paint = if (totalsRowCells != null && index == allRows.lastIndex) headerCellPaint else cellPaint
            cellHeight(row, paint, columnWidths, padding)
        }
        val tableHeight = headerRowHeight + rowHeights.sum()
        val footerHeight = if (doc.footerLines.isEmpty()) 0 else {
            16 + doc.footerLines.sumOf { line -> measureCentered("${line.label} :  ${line.value}", footerLinePaint, canvasWidth) + 10 }
        }

        val bitmap = Bitmap.createBitmap(canvasWidth, y + tableHeight + footerHeight + margin, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var drawnY = margin
        drawnY += drawCentered(canvas, doc.title, drawnY, titlePaint, canvasWidth) + 16
        doc.headerLines.forEach { line ->
            drawnY += drawCentered(canvas, "${line.label} :  ${line.value}", drawnY, headerLinePaint, canvasWidth) + 6
        }
        drawnY += 16

        drawRow(canvas, columns, headerCellPaint, tableLeft, drawnY, columnWidths, headerRowHeight, COLOR_HEADER_BG, padding)
        drawnY += headerRowHeight
        allRows.forEachIndexed { index, row ->
            val isTotalsRow = totalsRowCells != null && index == allRows.lastIndex
            val paint = if (isTotalsRow) headerCellPaint else cellPaint
            drawRow(canvas, row, paint, tableLeft, drawnY, columnWidths, rowHeights[index], if (isTotalsRow) COLOR_HEADER_BG else null, padding)
            drawnY += rowHeights[index]
        }

        val borderPaint = Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 2f }
        canvas.drawRect(tableLeft.toFloat(), (drawnY - tableHeight).toFloat(), (tableLeft + tableWidth).toFloat(), drawnY.toFloat(), borderPaint)
        var colX = tableLeft
        for (col in 0 until columns.size - 1) {
            colX += columnWidths[col]
            canvas.drawLine(colX.toFloat(), (drawnY - tableHeight).toFloat(), colX.toFloat(), drawnY.toFloat(), borderPaint)
        }
        var lineY = (drawnY - tableHeight + headerRowHeight).toFloat()
        canvas.drawLine(tableLeft.toFloat(), lineY, (tableLeft + tableWidth).toFloat(), lineY, borderPaint)
        rowHeights.dropLast(1).forEach { h ->
            lineY += h
            canvas.drawLine(tableLeft.toFloat(), lineY, (tableLeft + tableWidth).toFloat(), lineY, borderPaint)
        }

        if (doc.footerLines.isNotEmpty()) {
            drawnY += 16
            doc.footerLines.forEach { line ->
                drawnY += drawCenteredFooterLine(canvas, line, drawnY, footerLinePaint, canvasWidth) + 10
            }
        }

        return bitmap
    }

    private fun cellHeight(cells: List<String>, paint: TextPaint, columnWidths: List<Int>, padding: Int): Int =
        cells.mapIndexed { i, cell -> buildLayout(cell, paint, columnWidths[i] - 2 * padding).height }.max() + 2 * padding

    private fun drawRow(
        canvas: Canvas,
        cells: List<String>,
        paint: TextPaint,
        left: Int,
        top: Int,
        columnWidths: List<Int>,
        rowHeight: Int,
        bgColor: Int?,
        padding: Int,
    ) {
        var x = left
        cells.forEachIndexed { col, cell ->
            val columnWidth = columnWidths[col]
            if (bgColor != null) {
                canvas.drawRect(x.toFloat(), top.toFloat(), (x + columnWidth).toFloat(), (top + rowHeight).toFloat(), Paint().apply { color = bgColor })
            }
            val layout = buildLayout(cell, paint, columnWidth - 2 * padding)
            canvas.save()
            canvas.translate((x + padding).toFloat(), (top + (rowHeight - layout.height) / 2).toFloat())
            layout.draw(canvas)
            canvas.restore()
            x += columnWidth
        }
    }

    private fun drawCenteredFooterLine(canvas: Canvas, line: PrintLine, y: Int, paint: TextPaint, canvasWidth: Int): Int {
        val labelPart = "${line.label} :  "
        val full = SpannableString(labelPart + line.value).apply {
            if (line.highlight) {
                setSpan(ForegroundColorSpan(COLOR_RED), labelPart.length, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val layout = buildLayout(full, paint, canvasWidth)
        canvas.save()
        canvas.translate(0f, y.toFloat())
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    private fun textPaint(spSize: Float, typeface: Typeface, bold: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
            this.textSize = spSize
            this.color = Color.BLACK
        }

    private fun buildLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, max(width, 1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()

    private fun measureCentered(text: String, paint: TextPaint, width: Int): Int = buildLayout(text, paint, width).height

    private fun drawCentered(canvas: Canvas, text: String, y: Int, paint: TextPaint, canvasWidth: Int): Int {
        val layout = buildLayout(text, paint, canvasWidth)
        canvas.save()
        canvas.translate(0f, y.toFloat())
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }
}
