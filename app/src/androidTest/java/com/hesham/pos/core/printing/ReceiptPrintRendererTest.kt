package com.hesham.pos.core.printing

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptPrintRendererTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun render_producesA576pxWideBitmapTallerThanJustTheTitle() {
        val doc = ReceiptPrintDocument(
            title = "فاتورة مبيعات",
            headerLines = listOf(PrintLine("رقم الفاتورة", "INV26-110001")),
            items = listOf(PrintItemRow(1, "مصفاية زيت ريو", "75.000", "15.000 x 5")),
            footerLines = listOf(PrintLine("الرصيد بعد الفاتورة", "25.000", highlight = true)),
        )

        val bitmap = ReceiptPrintRenderer.render(context, doc)

        assertEquals(576, bitmap.width)
        assertTrue(bitmap.height > 200)
    }

    @Test
    fun render_withNoItemsOrFooterStillProducesAValidBitmap() {
        val doc = ReceiptPrintDocument(title = "سند قبض", headerLines = listOf(PrintLine("رقم السند", "RI26-110001")))

        val bitmap = ReceiptPrintRenderer.render(context, doc)

        assertEquals(576, bitmap.width)
        assertTrue(bitmap.height > 0)
    }
}
