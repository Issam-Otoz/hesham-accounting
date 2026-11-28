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
import android.text.TextPaint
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
    private const val MIN_COLUMN_WIDTH = 160
    private const val PADDING = 12

    fun render(context: Context, doc: TablePrintDocument): Bitmap {
        val typeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        val columnWidth = MIN_COLUMN_WIDTH
        val tableWidth = columnWidth * doc.columns.size
        val canvasWidth = max(tableWidth, 600)
        val margin = 24

        val titlePaint = textPaint(26f, typeface, bold = true)
        val headerLinePaint = textPaint(16f, typeface)
        val cellPaint = textPaint(15f, typeface)
        val headerCellPaint = textPaint(15f, typeface, bold = true)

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
        val headerRowHeight = cellHeight(doc.columns, headerCellPaint, columnWidth)
        val rowHeights = doc.rows.map { row -> cellHeight(row, cellPaint, columnWidth) }
        val tableHeight = headerRowHeight + rowHeights.sum()

        val bitmap = Bitmap.createBitmap(canvasWidth, y + tableHeight + margin, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var drawnY = margin
        drawnY += drawCentered(canvas, doc.title, drawnY, titlePaint, canvasWidth) + 16
        doc.headerLines.forEach { line ->
            drawnY += drawCentered(canvas, "${line.label} :  ${line.value}", drawnY, headerLinePaint, canvasWidth) + 6
        }
        drawnY += 16

        drawRow(canvas, doc.columns, headerCellPaint, tableLeft, drawnY, columnWidth, headerRowHeight, COLOR_HEADER_BG)
        drawnY += headerRowHeight
        doc.rows.forEachIndexed { index, row ->
            drawRow(canvas, row, cellPaint, tableLeft, drawnY, columnWidth, rowHeights[index], null)
            drawnY += rowHeights[index]
        }

        val borderPaint = Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 2f }
        canvas.drawRect(tableLeft.toFloat(), (drawnY - tableHeight).toFloat(), (tableLeft + tableWidth).toFloat(), drawnY.toFloat(), borderPaint)
        for (col in 1 until doc.columns.size) {
            val x = (tableLeft + col * columnWidth).toFloat()
            canvas.drawLine(x, (drawnY - tableHeight).toFloat(), x, drawnY.toFloat(), borderPaint)
        }
        var lineY = (drawnY - tableHeight + headerRowHeight).toFloat()
        canvas.drawLine(tableLeft.toFloat(), lineY, (tableLeft + tableWidth).toFloat(), lineY, borderPaint)
        rowHeights.dropLast(1).forEach { h ->
            lineY += h
            canvas.drawLine(tableLeft.toFloat(), lineY, (tableLeft + tableWidth).toFloat(), lineY, borderPaint)
        }

        return bitmap
    }

    private fun cellHeight(cells: List<String>, paint: TextPaint, columnWidth: Int): Int =
        cells.maxOf { buildLayout(it, paint, columnWidth - 2 * PADDING).height } + 2 * PADDING

    private fun drawRow(
        canvas: Canvas,
        cells: List<String>,
        paint: TextPaint,
        left: Int,
        top: Int,
        columnWidth: Int,
        rowHeight: Int,
        bgColor: Int?,
    ) {
        cells.forEachIndexed { col, cell ->
            val x = left + col * columnWidth
            if (bgColor != null) {
                canvas.drawRect(x.toFloat(), top.toFloat(), (x + columnWidth).toFloat(), (top + rowHeight).toFloat(), Paint().apply { color = bgColor })
            }
            val layout = buildLayout(cell, paint, columnWidth - 2 * PADDING)
            canvas.save()
            canvas.translate((x + PADDING).toFloat(), (top + (rowHeight - layout.height) / 2).toFloat())
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun textPaint(spSize: Float, typeface: Typeface, bold: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
            this.textSize = spSize
            this.color = Color.BLACK
        }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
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
