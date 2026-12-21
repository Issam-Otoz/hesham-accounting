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

    /** Renders the same two lines as the client's printed receipt, in the format
     * [com.hesham.pos.feature.sales.buildInvoicePrintDocument] produces, and keeps the image on
     * the device so the "$" placement can be checked by eye (bidi can move a symbol around). */
    @Test
    fun render_priceQtyLineWithCurrencySign_savedForInspection() {
        val doc = ReceiptPrintDocument(
            title = "فاتورة مبيعات",
            headerLines = listOf(PrintLine("رقم الفاتورة", "INV26-120009")),
            items = listOf(
                PrintItemRow(1, "بوجي عادي 51 تعليب وكالة", "20", "20$ × 1"),
                PrintItemRow(2, "حساس كرنك ريو تعليب وكالة", "8", "2$ × 4"),
                PrintItemRow(3, "قطعة بسعر كبير", "3,751.5", "1,250.5$ × 3"),
            ),
            footerLines = listOf(PrintLine("مجموع الفاتورة بالدولار", "28")),
        )

        val bitmap = ReceiptPrintRenderer.render(context, doc)

        assertEquals(576, bitmap.width)
        val dir = context.getExternalFilesDir(null) ?: return
        java.io.FileOutputStream(java.io.File(dir, "receipt_price_qty.png")).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /** Syrian-pound invoice: "130,000 ليرة سورية × 2" must keep the pound sign next to the price. */
    @Test
    fun render_priceQtyLineInPounds_savedForInspection() {
        val doc = ReceiptPrintDocument(
            title = "فاتورة مبيعات",
            headerLines = listOf(PrintLine("رقم الفاتورة", "INV26-120001")),
            items = listOf(
                PrintItemRow(1, "فلتر زيت", "260,000", "130,000 ليرة سورية × 2"),
                PrintItemRow(2, "فلتر هواء", "100,000", "100,000 ليرة سورية × 1"),
            ),
            footerLines = listOf(PrintLine("مجموع الفاتورة", "360,000 ليرة سورية")),
        )

        val bitmap = ReceiptPrintRenderer.render(context, doc)

        assertEquals(576, bitmap.width)
        val dir = context.getExternalFilesDir(null) ?: return
        java.io.FileOutputStream(java.io.File(dir, "receipt_price_qty_syp.png")).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
