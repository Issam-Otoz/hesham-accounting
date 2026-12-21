package com.hesham.pos.core.printing.escpos

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hesham.pos.core.settings.PrinterType
import com.hesham.pos.core.settings.SelectedPrinter
import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * No printer exists on a test device, so a print can only fail — what matters is HOW. The
 * regression this guards: the dispatcher used to look the Bluetooth adapter up through a service
 * lookup that always returns null, so every print died with "No Bluetooth adapter" before any
 * connection was attempted, on every device, printer or not.
 */
@RunWith(AndroidJUnit4::class)
class EscPosPrintDispatcherTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val bitmap = Bitmap.createBitmap(576, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    @Test
    fun bluetoothPrint_getsPastAdapterLookup() {
        val printer = SelectedPrinter(PrinterType.BLUETOOTH, "00:11:22:33:44:55", "test printer")
        try {
            EscPosPrintDispatcher.print(context, printer, bitmap)
            fail("there is no printer at this address, the print cannot have succeeded")
        } catch (e: IOException) {
            // Acceptable: Bluetooth off, or the (non-existent) printer refused/timed out.
            Log.i(TAG, "bluetooth print failed with IOException: ${e.message}")
            assertFalse(
                "adapter lookup must not be what fails: ${e.message}",
                hasBluetooth() && e.message.orEmpty().contains("no Bluetooth adapter", ignoreCase = true),
            )
        } catch (e: SecurityException) {
            // Acceptable: BLUETOOTH_CONNECT is not granted to the test process — and being asked
            // for it means the code got as far as the real Bluetooth call.
            Log.i(TAG, "bluetooth print failed with SecurityException: ${e.message}")
        }
    }

    @Test
    fun malformedAddress_isReportedAsIoFailure_notACrash() {
        if (!hasBluetooth()) return
        val printer = SelectedPrinter(PrinterType.BLUETOOTH, "not-a-mac", "broken")
        try {
            EscPosPrintDispatcher.print(context, printer, bitmap)
            fail("a malformed address cannot print")
        } catch (e: IOException) {
            // expected: either "Bluetooth is off" or "bad printer address"
        }
    }

    private companion object {
        const val TAG = "EscPosDispatcherTest"
    }

    private fun hasBluetooth(): Boolean =
        context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter != null
}
