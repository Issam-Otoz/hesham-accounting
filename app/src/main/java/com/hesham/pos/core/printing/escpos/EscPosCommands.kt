package com.hesham.pos.core.printing.escpos

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Raw ESC/POS byte-command builders for thermal printers that don't register as an Android print
 * service (the common case for cheap wired/Bluetooth receipt printers — designer note: "اختيار
 * الطابعة سلكي او بلوتوث"). Arabic text has no reliable ESC/POS codepage across printer models, so
 * rather than mapping glyphs to a codepage, the whole receipt is sent as a monochrome raster image
 * (`GS v 0`) using the exact same [com.hesham.pos.core.printing.ReceiptPrintRenderer] bitmap used
 * for system print and PDF export — one renderer, three outputs.
 */
object EscPosCommands {

    /** ESC @ — resets the printer to its power-on defaults. */
    fun init(): ByteArray = byteArrayOf(0x1B, 0x40)

    /** ESC d n — feeds n lines, used as trailing whitespace before a cut. */
    fun feed(lines: Int): ByteArray = byteArrayOf(0x1B, 0x64, lines.toByte())

    /** GS V 0 — full paper cut. */
    fun cutFull(): ByteArray = byteArrayOf(0x1D, 0x56, 0x00)

    /**
     * GS v 0 — prints [bitmap] as a monochrome raster image, split into [MAX_BAND_HEIGHT]-row bands
     * each sent as its own GS v 0 command. A full invoice/report can be taller than many cheap
     * thermal printers' internal image buffer accepts in one shot — on real hardware that silently
     * drops or garbles a single oversized command instead of erroring, which looks exactly like "the
     * printer doesn't work" with no error anywhere in the app. Banding keeps every single command
     * small regardless of how tall the source document is. [bitmap] width is rounded up to a
     * multiple of 8 (each row is byte-packed, 1 bit per pixel, MSB first); a pixel darker than the
     * midpoint luminance prints as black.
     */
    fun rasterImage(bitmap: Bitmap): ByteArray {
        val widthBytes = (bitmap.width + 7) / 8
        return (0 until bitmap.height step MAX_BAND_HEIGHT).fold(ByteArray(0)) { acc, bandStart ->
            val bandHeight = minOf(MAX_BAND_HEIGHT, bitmap.height - bandStart)
            acc + rasterBand(bitmap, widthBytes, bandStart, bandHeight)
        }
    }

    private fun rasterBand(bitmap: Bitmap, widthBytes: Int, startY: Int, height: Int): ByteArray {
        val data = ByteArray(widthBytes * height)
        for (y in 0 until height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, startY + y)
                val luminance = (Color.red(pixel) * 0.299 + Color.green(pixel) * 0.587 + Color.blue(pixel) * 0.114)
                val isBlack = luminance < 128
                if (isBlack) {
                    val byteIndex = y * widthBytes + x / 8
                    val bitIndex = 7 - (x % 8)
                    data[byteIndex] = (data[byteIndex].toInt() or (1 shl bitIndex)).toByte()
                }
            }
        }

        val header = byteArrayOf(
            0x1D, 0x76, 0x30, 0x00,
            (widthBytes and 0xFF).toByte(), ((widthBytes shr 8) and 0xFF).toByte(),
            (height and 0xFF).toByte(), ((height shr 8) and 0xFF).toByte(),
        )
        return header + data
    }

    /** Conservative band height that stays well under the smallest commonly-documented buffer limit
     * across cheap ESC/POS-compatible thermal printers. */
    private const val MAX_BAND_HEIGHT = 240
}
