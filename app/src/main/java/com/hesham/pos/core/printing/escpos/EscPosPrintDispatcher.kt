package com.hesham.pos.core.printing.escpos

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.graphics.Bitmap
import android.hardware.usb.UsbManager
import androidx.core.content.getSystemService
import com.hesham.pos.core.settings.PrinterType
import com.hesham.pos.core.settings.SelectedPrinter
import java.io.IOException

/** Resolves a [SelectedPrinter] (just a type + address persisted in Settings) to a live connection and writes [bitmap] to it as ESC/POS raster bytes. */
object EscPosPrintDispatcher {

    /** Printable dot width of an 80mm / 203dpi receipt printer (the client's is a "P80" ESC/POS unit). */
    const val RECEIPT_WIDTH_DOTS = 576

    @Throws(IOException::class)
    fun print(context: Context, printer: SelectedPrinter, bitmap: Bitmap) {
        val bytes = EscPosCommands.init() + EscPosCommands.rasterImage(fitToPaper(bitmap)) + EscPosCommands.feed(3) + EscPosCommands.cutFull()
        when (printer.type) {
            PrinterType.BLUETOOTH -> {
                // Must go through BluetoothManager: BluetoothAdapter is not itself a registered
                // system service, so getSystemService<BluetoothAdapter>() always returns null —
                // which is what this used to call, making every single Bluetooth print fail with
                // the generic "couldn't print" toast before a connection was even attempted.
                val adapter = context.getSystemService<BluetoothManager>()?.adapter
                    ?: throw IOException("no Bluetooth adapter")
                if (!adapter.isEnabled) throw IOException("Bluetooth is off")
                if (!BluetoothAdapter.checkBluetoothAddress(printer.address)) {
                    throw IOException("bad printer address ${printer.address}")
                }
                // getRemoteDevice, not a bondedDevices lookup: the Settings picker also lists
                // printers found by a live scan that were never paired in system settings, and
                // connecting an RFCOMM socket to one of those triggers pairing on its own.
                val device = adapter.getRemoteDevice(printer.address)
                // An in-flight discovery starves the RFCOMM connect and makes it time out. Needs
                // BLUETOOTH_SCAN on Android 12+, so a missing grant must not abort the print.
                runCatching { adapter.cancelDiscovery() }
                EscPosBluetoothPrinter(device).print(bytes)
            }
            PrinterType.USB -> {
                val usbManager = context.getSystemService<UsbManager>() ?: throw IOException("no USB manager")
                val device = usbManager.deviceList.values.firstOrNull { it.deviceName == printer.address }
                    ?: throw IOException("printer ${printer.address} is no longer attached")
                EscPosUsbPrinter(usbManager, device).print(bytes)
            }
        }
    }

    /**
     * A raster wider than the print head is not scaled by the printer — it is cropped or printed
     * as garbage. Receipts are already rendered at [RECEIPT_WIDTH_DOTS]; this is the safety net
     * for anything else that reaches the raw path.
     */
    private fun fitToPaper(bitmap: Bitmap): Bitmap {
        if (bitmap.width <= RECEIPT_WIDTH_DOTS) return bitmap
        val scaledHeight = (bitmap.height.toLong() * RECEIPT_WIDTH_DOTS / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, RECEIPT_WIDTH_DOTS, scaledHeight, true)
    }
}
