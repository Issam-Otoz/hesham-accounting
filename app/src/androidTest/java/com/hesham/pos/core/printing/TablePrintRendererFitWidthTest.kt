package com.hesham.pos.core.printing

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hesham.pos.core.printing.escpos.EscPosCommands
import com.hesham.pos.core.printing.escpos.EscPosPrintDispatcher
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A report sent to the receipt printer must be exactly the print head's width — a wider raster is
 * cropped or printed as garbage by the printer, it is never scaled.
 */
@RunWith(AndroidJUnit4::class)
class TablePrintRendererFitWidthTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val debtReport = TablePrintDocument(
        title = "تقرير الديون",
        headerLines = listOf(PrintLine("الرقم", "REP26-120003"), PrintLine("التاريخ", "13/12/2026")),
        columns = listOf("الرقم", "العميل", "آخر زيارة", "عدد الفواتير", "الدين"),
        rows = listOf(
            listOf("1", "محمد التجريبي صاحب الاسم الطويل", "13/12/2026", "12", "1,234,567.5"),
            listOf("2", "أحمد", "01/11/2026", "3", "(284)"),
        ),
        columnWeights = listOf(0.6f, 2.2f, 1.3f, 1f, 1.3f),
        totalsRow = listOf("", "الإجمالي", "", "15", "1,234,283.5"),
    )

    @Test
    fun naturalWidth_isWiderThanTheReceiptPrinter() {
        // Guards the premise: without fitWidth this document really does not fit an 80mm head.
        val bitmap = TablePrintRenderer.render(context, debtReport)
        assertTrue(bitmap.width > EscPosPrintDispatcher.RECEIPT_WIDTH_DOTS)
    }

    @Test
    fun fitWidth_rendersExactlyThePrintHeadWidth() {
        val bitmap = TablePrintRenderer.render(context, debtReport, fitWidth = EscPosPrintDispatcher.RECEIPT_WIDTH_DOTS)
        assertEquals(EscPosPrintDispatcher.RECEIPT_WIDTH_DOTS, bitmap.width)
        assertTrue(bitmap.height > 0)
        // 576 dots = 72 bytes per raster row, in every band header.
        val command = EscPosCommands.rasterImage(bitmap)
        assertEquals(72, (command[4].toInt() and 0xFF) or ((command[5].toInt() and 0xFF) shl 8))
        save(bitmap, "table_fit_576.png")
    }

    /** Kept on the device so the rendering can be pulled and looked at by a human. */
    private fun save(bitmap: Bitmap, name: String) {
        val dir = context.getExternalFilesDir(null) ?: return
        FileOutputStream(File(dir, name)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
