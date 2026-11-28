package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream

/**
 * Hands a rendered [Bitmap] to Android's system Print dialog — works for "Save as PDF", a regular
 * office printer, and any thermal/receipt printer that registers as an Android print service. The
 * suggested media size matches the bitmap's own aspect ratio (a receipt-shaped page) rather than A4,
 * since the content itself is the receipt-width layout from Figma node 8:3; the print dialog still
 * lets the user pick a different size if their printer reports its own.
 */
object SystemPrinter {

    fun print(context: Context, jobName: String, bitmap: Bitmap) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val widthMils = 3000 // 3 inches, close to 80mm receipt paper
        val heightMils = (bitmap.height.toFloat() / bitmap.width * widthMils).toInt().coerceAtLeast(1000)
        val mediaSize = PrintAttributes.MediaSize("receipt", "Receipt", widthMils, heightMils)
        val attributes = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setResolution(PrintAttributes.Resolution("default", "default", 300, 300))
            .setMinMargins(PrintAttributes.Margins(0, 0, 0, 0))
            .build()

        printManager.print(jobName, BitmapPrintAdapter(bitmap), attributes)
    }

    private class BitmapPrintAdapter(private val bitmap: Bitmap) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("document.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, oldAttributes != newAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            document.finishPage(page)
            FileOutputStream(destination.fileDescriptor).use { document.writeTo(it) }
            document.close()
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        }
    }
}
