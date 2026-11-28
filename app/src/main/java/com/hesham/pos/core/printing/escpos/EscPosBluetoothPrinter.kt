package com.hesham.pos.core.printing.escpos

import android.bluetooth.BluetoothDevice
import java.io.IOException
import java.util.UUID

/**
 * Writes raw ESC/POS bytes to a paired Bluetooth receipt printer over the standard Serial Port
 * Profile. [device] must already be bonded/paired by the user (via Android's own Bluetooth
 * settings or a device-picker Settings will add in Phase 7) — this class only opens the socket and
 * writes; it has no pairing or device-discovery UI of its own.
 */
class EscPosBluetoothPrinter(private val device: BluetoothDevice) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    /** Throws [IOException] on any connection/write failure — callers should catch and surface a user-facing error. */
    @Throws(IOException::class)
    fun print(bytes: ByteArray) {
        val socket = device.createRfcommSocketToServiceRecord(sppUuid)
        try {
            socket.connect()
            socket.outputStream.write(bytes)
            socket.outputStream.flush()
        } finally {
            socket.close()
        }
    }
}
