package com.hesham.pos.core.printing.escpos

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import java.io.IOException

/**
 * Writes raw ESC/POS bytes to a wired USB receipt printer (designer note: "سلكي" — wired). Most
 * USB thermal printers expose a single bulk-OUT endpoint on their printer interface; this finds
 * that endpoint and writes to it directly, bypassing any Android print-service driver (since cheap
 * thermal printers typically don't ship one). The caller is responsible for having already been
 * granted [UsbManager] permission for [device] (Phase 7's device-picker will request it).
 */
class EscPosUsbPrinter(private val usbManager: UsbManager, private val device: UsbDevice) {

    @Throws(IOException::class)
    fun print(bytes: ByteArray) {
        val printerInterface = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            ?: throw IOException("No printer interface found on ${device.deviceName}")

        val endpoint = (0 until printerInterface.endpointCount)
            .map { printerInterface.getEndpoint(it) }
            .firstOrNull { it.direction == UsbConstants.USB_DIR_OUT }
            ?: throw IOException("No bulk-OUT endpoint found on ${device.deviceName}")

        val connection: UsbDeviceConnection = usbManager.openDevice(device)
            ?: throw IOException("Could not open USB device ${device.deviceName}")

        try {
            connection.claimInterface(printerInterface, true)
            val sent = connection.bulkTransfer(endpoint, bytes, bytes.size, 5_000)
            if (sent < 0) throw IOException("USB write failed for ${device.deviceName}")
            connection.releaseInterface(printerInterface)
        } finally {
            connection.close()
        }
    }
}
