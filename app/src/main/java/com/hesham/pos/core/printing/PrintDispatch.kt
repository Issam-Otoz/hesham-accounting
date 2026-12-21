package com.hesham.pos.core.printing

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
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
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.print_raw_sent), Toast.LENGTH_SHORT).show()
            }
        } catch (e: IOException) {
            // The technical reason is appended on purpose: there is no way to attach a debugger to
            // the client's printer, so the toast itself has to say whether Bluetooth was off, the
            // connection was refused, the printer was out of range, etc.
            Log.w("PrintDispatch", "raw print failed", e)
            val reason = e.message?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.print_raw_failed) + reason, Toast.LENGTH_LONG).show()
            }
        } catch (e: SecurityException) {
            // BLUETOOTH_CONNECT is only ever requested from the Settings printer picker, on a
            // completely different screen from every print button — if it was never granted (or
            // was revoked, e.g. Android's auto-reset-unused-permissions), connecting here throws
            // this instead of IOException, and would otherwise silently crash the print coroutine
            // with no visible error at all: looks exactly like "the printer doesn't work."
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.print_raw_permission_missing), Toast.LENGTH_LONG).show()
            }
        }
    } else {
        SystemPrinter.print(context, jobName, bitmap)
    }
}
