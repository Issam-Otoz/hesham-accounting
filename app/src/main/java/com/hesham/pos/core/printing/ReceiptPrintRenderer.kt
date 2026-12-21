package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.core.content.res.ResourcesCompat
import com.hesham.pos.R

/**
 * Renders a [ReceiptPrintDocument] into a Bitmap matching Figma node 8:3 (the only print layout in
 * the file) at 576px width — the standard 80mm/203dpi thermal-printer raster width, also a fine
 * resolution for a PDF page or the system print dialog. Proportions (font sizes, row heights,
 * margins) are the Figma frame's own values scaled from its ~310px mock width up to 576px; the
 * page height is computed from content, not fixed, since a real document has an arbitrary number
 * of lines/items where the mock only showed three.
 */
object ReceiptPrintRenderer {

    private const val CANVAS_WIDTH = 576
    private const val SCALE = CANVAS_WIDTH / 310f

    private const val COLOR_BLUE = 0xFF3867AE.toInt() // price×qty — matches theme BrandBlue
    private const val COLOR_RED = 0xFFEA1A2F.toInt() // balance-after value — Figma-exact, no theme match
    private const val COLOR_ROW_BG = 0x3B7294EA // rgba(114,148,234,0.23) — matches theme LabelPillBackground

    private val marginH = 16 * SCALE
    private val contentWidth get() = (CANVAS_WIDTH - 2 * marginH).toInt()

    fun render(context: Context, doc: ReceiptPrintDocument): Bitmap {
        val typeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        val height = layout(doc, typeface, canvas = null)
        val bitmap = Bitmap.createBitmap(CANVAS_WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        layout(doc, typeface, canvas)
        return bitmap
    }

    /** Single layout pass; draws when [canvas] is non-null, otherwise just measures. Returns total height. */
    private fun layout(doc: ReceiptPrintDocument, typeface: Typeface, canvas: Canvas?): Int {
        var y = (24 * SCALE).toInt()

        y += drawCentered(canvas, doc.title, y, textPaint(22f, typeface, bold = true)) + (16 * SCALE).toInt()

        val headerPaint = textPaint(12f, typeface)
        doc.headerLines.forEach { line ->
            y += drawCentered(canvas, "${line.label} :  ${line.value}", y, headerPaint) + (6 * SCALE).toInt()
        }
        y += (20 * SCALE).toInt()

        val namePaint = textPaint(13f, typeface, bold = true)
        val amountPaint = textPaint(13f, typeface, bold = true)
        val priceQtyPaint = textPaint(13f, typeface, color = COLOR_BLUE)
        doc.items.forEachIndexed { index, item ->
            // Client reference: index/name on the right and that item's total amount on the left of
            // the SAME row ("بالطباعة هيك لازم"), with qty×price on its own line below in blue —
            // not three independently-centered lines as before.
            y += drawItemRow(canvas, "${"%02d".format(item.index)}    ${item.name}", item.amount, y, namePaint, amountPaint) + (4 * SCALE).toInt()
            y += drawCentered(canvas, item.priceQty, y, priceQtyPaint) + (14 * SCALE).toInt()
            // A hairline between items — without it, consecutive items' stacked
            // name/amount/price×qty lines ran together into one hard-to-read block
            // (client feedback: "مو ظابط تنسيق الفاتورة").
            if (index != doc.items.lastIndex) {
                canvas?.drawLine(
                    marginH,
                    y.toFloat(),
                    (CANVAS_WIDTH - marginH),
                    y.toFloat(),
                    Paint().apply { color = Color.LTGRAY },
                )
                y += (10 * SCALE).toInt()
            }
        }

        if (doc.items.isNotEmpty() && doc.footerLines.isNotEmpty()) {
            y += (8 * SCALE).toInt()
            canvas?.drawLine(0f, y.toFloat(), CANVAS_WIDTH.toFloat(), y.toFloat(), Paint().apply { color = Color.BLACK })
            y += (8 * SCALE).toInt()
        }

        val rowHeight = (28 * SCALE).toInt()
        val footerPaint = textPaint(13f, typeface, bold = true)
        doc.footerLines.forEachIndexed { index, line ->
            if (canvas != null && index % 2 == 0) {
                canvas.drawRect(0f, y.toFloat(), CANVAS_WIDTH.toFloat(), (y + rowHeight).toFloat(), Paint().apply { color = COLOR_ROW_BG })
            }
            drawLabelValueRow(canvas, line, y, rowHeight, footerPaint)
            y += rowHeight
        }

        y += (24 * SCALE).toInt()
        return y
    }

    private fun textPaint(spSize: Float, typeface: Typeface, bold: Boolean = false, color: Int = Color.BLACK): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
            this.textSize = spSize * SCALE
            this.color = color
        }

    private fun buildLayout(text: CharSequence, paint: TextPaint, alignment: Layout.Alignment, width: Int = contentWidth): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1f)
            .build()

    private fun drawCentered(canvas: Canvas?, text: String, y: Int, paint: TextPaint): Int {
        val layout = buildLayout(text, paint, Layout.Alignment.ALIGN_CENTER)
        drawLayout(canvas, layout, y)
        return layout.height
    }

    /** Right-aligned within the content width, matching the item name+index line's RTL block alignment. */
    private fun drawRightAligned(canvas: Canvas?, text: String, y: Int, paint: TextPaint): Int {
        val layout = buildLayout(text, paint, Layout.Alignment.ALIGN_NORMAL)
        drawLayout(canvas, layout, y)
        return layout.height
    }

    /** Index+name right-aligned (wraps to multiple lines for long names), with the amount pinned to
     * the left margin, vertically centered on the name block's first line. The name layout is
     * narrowed by the amount's own measured width (+ a gap) so a long name wraps to a second line
     * before it reaches the amount's column instead of drawing on top of it (client: "لازم يلف
     * لسطر تاني بدل ما يتراكب فوق الرقم"). */
    private fun drawItemRow(canvas: Canvas?, name: String, amount: String, y: Int, namePaint: TextPaint, amountPaint: TextPaint): Int {
        val gap = (8 * SCALE).toInt()
        val amountWidth = amountPaint.measureText(amount).toInt()
        val nameWidth = (contentWidth - amountWidth - gap).coerceAtLeast((contentWidth * 0.4f).toInt())
        // Right edge of the (narrower) name box must stay pinned to the content area's right
        // margin — RTL text wraps from there — so the box shrinks from its left edge inward.
        val nameLayout = buildLayout(name, namePaint, Layout.Alignment.ALIGN_NORMAL, width = nameWidth)
        val nameXOffset = marginH + (contentWidth - nameWidth)
        canvas?.let {
            it.save()
            it.translate(nameXOffset, y.toFloat())
            nameLayout.draw(it)
            it.restore()
            val firstLineHeight = nameLayout.getLineBottom(0) - nameLayout.getLineTop(0)
            val baseline = y + (firstLineHeight - amountPaint.ascent() - amountPaint.descent()) / 2
            it.drawText(amount, marginH, baseline, amountPaint)
        }
        return nameLayout.height
    }

    /** A footer row's text is one centered line, with only the value portion colored (red when highlighted). */
    private fun drawLabelValueRow(canvas: Canvas?, line: PrintLine, y: Int, rowHeight: Int, paint: TextPaint) {
        val labelPart = "${line.label} :  "
        val full = SpannableString(labelPart + line.value).apply {
            if (line.highlight) {
                setSpan(ForegroundColorSpan(COLOR_RED), labelPart.length, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val layout = buildLayout(full, paint, Layout.Alignment.ALIGN_CENTER)
        drawLayout(canvas, layout, y + (rowHeight - layout.height) / 2)
    }

    private fun drawLayout(canvas: Canvas?, layout: StaticLayout, y: Int) {
        canvas?.let {
            it.save()
            it.translate(marginH, y.toFloat())
            layout.draw(it)
            it.restore()
        }
    }
}
