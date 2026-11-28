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
     * GS v 0 — prints [bitmap] as a monochrome raster image. [bitmap] width is rounded up to a
     * multiple of 8 (each row is byte-packed, 1 bit per pixel, MSB first); a pixel darker than the
     * midpoint luminance prints as black. Returns the full command including the 1D 76 30 header,
     * the m/xL/xH/yL/yH size fields, and the row data.
     */
    fun rasterImage(bitmap: Bitmap): ByteArray {
        val widthBytes = (bitmap.width + 7) / 8
        val height = bitmap.height
        val data = ByteArray(widthBytes * height)

        for (y in 0 until height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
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
}
