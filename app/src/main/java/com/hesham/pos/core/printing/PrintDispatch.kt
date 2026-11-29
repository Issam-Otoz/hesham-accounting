package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import com.hesham.pos.R
import com.hesham.pos.core.printing.escpos.EscPosPrintDispatcher
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared by every print button: routes through the raw ESC/POS printer configured in Settings when
 * one is enabled and selected, otherwise falls back to the system Print dialog (Phase 6's original
 * behavior). No silent fallback on an ESC/POS failure — the user picked a specific printer, so a
 * failure is reported rather than quietly substituting a different pipeline.
 */
suspend fun dispatchPrint(context: Context, settings: PrintSettingsUiState, jobName: String, bitmap: Bitmap) {
    val printer = settings.selectedPrinter
    if (settings.useRawPrinter && printer != null) {
        try {
            EscPosPrintDispatcher.print(context, printer, bitmap)
        } catch (e: IOException) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.print_raw_failed), Toast.LENGTH_LONG).show()
            }
        }
    } else {
        SystemPrinter.print(context, jobName, bitmap)
    }
}
