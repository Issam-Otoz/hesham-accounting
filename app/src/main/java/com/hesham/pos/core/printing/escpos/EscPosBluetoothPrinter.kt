package com.hesham.pos.core.printing.escpos

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.util.UUID

/**
 * Writes raw ESC/POS bytes to a Bluetooth receipt printer over the standard Serial Port Profile.
 * [device] does not have to be bonded already — opening the socket starts pairing if needed. This
 * class only opens the socket and writes; device discovery lives in Settings.
 */
class EscPosBluetoothPrinter(private val device: BluetoothDevice) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    /** Throws [IOException] on any connection/write failure — callers should catch and surface a user-facing error. */
    @Throws(IOException::class)
    fun print(bytes: ByteArray) {
        val socket = connect()
        try {
            val out = socket.outputStream
            // Small chunks with a flush each: cheap printers have a tiny receive buffer and drop
            // data when a whole receipt image is pushed at them in a single write.
            var offset = 0
            while (offset < bytes.size) {
                val length = minOf(CHUNK_SIZE, bytes.size - offset)
                out.write(bytes, offset, length)
                out.flush()
                offset += length
                Thread.sleep(CHUNK_PAUSE_MS)
            }
            // flush() only hands the bytes to the Bluetooth stack; closing straight away cuts off
            // whatever is still in flight, so the receipt comes out truncated or not at all.
            Thread.sleep(DRAIN_BEFORE_CLOSE_MS)
        } finally {
            runCatching { socket.close() }
        }
    }

    /**
     * Secure SPP first, then the insecure variant: many low-cost thermal printers only accept an
     * unauthenticated RFCOMM link and refuse (or time out on) the secure one.
     */
    private fun connect(): BluetoothSocket {
        val secure = device.createRfcommSocketToServiceRecord(sppUuid)
        try {
            secure.connect()
            return secure
        } catch (secureFailure: IOException) {
            runCatching { secure.close() }
            val insecure = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
            try {
                insecure.connect()
                return insecure
            } catch (insecureFailure: IOException) {
                runCatching { insecure.close() }
                throw IOException("could not connect to ${device.address}: ${insecureFailure.message}", insecureFailure)
            }
        }
    }

    private companion object {
        const val CHUNK_SIZE = 2048
        const val CHUNK_PAUSE_MS = 15L
        const val DRAIN_BEFORE_CLOSE_MS = 1200L
    }
}
