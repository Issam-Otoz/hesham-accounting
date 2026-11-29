package com.hesham.pos.core.printing.escpos

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.graphics.Bitmap
import android.hardware.usb.UsbManager
import androidx.core.content.getSystemService
import com.hesham.pos.core.settings.PrinterType
import com.hesham.pos.core.settings.SelectedPrinter
import java.io.IOException

/** Resolves a [SelectedPrinter] (just a type + address persisted in Settings) to a live connection and writes [bitmap] to it as ESC/POS raster bytes. */
object EscPosPrintDispatcher {

    @Throws(IOException::class)
    fun print(context: Context, printer: SelectedPrinter, bitmap: Bitmap) {
        val bytes = EscPosCommands.init() + EscPosCommands.rasterImage(bitmap) + EscPosCommands.feed(3) + EscPosCommands.cutFull()
        when (printer.type) {
            PrinterType.BLUETOOTH -> {
                val adapter = context.getSystemService<BluetoothAdapter>() ?: throw IOException("No Bluetooth adapter")
                val device = adapter.bondedDevices.orEmpty().firstOrNull { it.address == printer.address }
                    ?: throw IOException("Printer ${printer.address} is no longer paired")
                EscPosBluetoothPrinter(device).print(bytes)
            }
            PrinterType.USB -> {
                val usbManager = context.getSystemService<UsbManager>() ?: throw IOException("No USB manager")
                val device = usbManager.deviceList.values.firstOrNull { it.deviceName == printer.address }
                    ?: throw IOException("Printer ${printer.address} is no longer attached")
                EscPosUsbPrinter(usbManager, device).print(bytes)
            }
        }
    }
}
