package com.hesham.pos.core.printing

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.hesham.pos.R

/** Shares a generated PDF — deliverable calls this "WhatsApp share", so it's tried first and falls back to the system chooser if WhatsApp isn't installed. */
object ShareSender {

    fun share(context: Context, pdfUri: Uri) {
        val whatsAppIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage("com.whatsapp")
        }
        if (whatsAppIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(whatsAppIntent)
            return
        }

        val chooserTarget = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(chooserTarget, context.getString(R.string.action_send)))
    }
}
