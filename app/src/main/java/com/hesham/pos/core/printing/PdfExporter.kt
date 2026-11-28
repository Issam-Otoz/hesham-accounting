package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Wraps a rendered [Bitmap] into a single-page PDF sized exactly to the bitmap (not A4) and exposes it via [FileProvider]. */
object PdfExporter {

    fun export(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = document.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        document.finishPage(page)

        val dir = File(context.cacheDir, "print").apply { mkdirs() }
        val file = File(dir, "$fileName.pdf")
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()

        return FileProvider.getUriForFile(context, "com.hesham.pos.fileprovider", file)
    }
}
