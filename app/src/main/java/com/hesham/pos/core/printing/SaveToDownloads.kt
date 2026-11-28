package com.hesham.pos.core.printing

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Saves a PDF produced by [PdfExporter] into the public Downloads folder — the ReceiptSuccessScreen's dedicated "حفظ" button (distinct from إرسال/share). */
object SaveToDownloads {

    fun save(context: Context, pdfUri: android.net.Uri, fileName: String): Boolean {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.pdf")
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val targetUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openInputStream(pdfUri)?.use { input ->
                resolver.openOutputStream(targetUri)?.use { output -> input.copyTo(output) }
            }
            true
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloadsDir.mkdirs()
            val target = File(downloadsDir, "$fileName.pdf")
            resolver.openInputStream(pdfUri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            true
        }
    }
}
