package com.hesham.pos.core.printing.escpos

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** [EscPosCommands.rasterImage] touches android.graphics.Bitmap, so this needs a real device/emulator, not a plain JVM test. */
@RunWith(AndroidJUnit4::class)
class EscPosRasterTest {

    @Test
    fun rasterImage_headerEncodesWidthBytesAndHeight() {
        // 10px wide rounds up to 2 bytes/row (16 bits); 4px tall.
        val bitmap = Bitmap.createBitmap(10, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

        val command = EscPosCommands.rasterImage(bitmap)

        assertEquals(0x1D, command[0].toInt() and 0xFF)
        assertEquals(0x76, command[1].toInt() and 0xFF)
        assertEquals(0x30, command[2].toInt() and 0xFF)
        assertEquals(2, command[4].toInt()) // xL = width in bytes (low byte)
        assertEquals(0, command[5].toInt()) // xH
        assertEquals(4, command[6].toInt()) // yL = height
        assertEquals(0, command[7].toInt()) // yH
        assertEquals(8 + 2 * 4, command.size) // header + widthBytes*height
    }

    @Test
    fun rasterImage_blackPixelSetsItsBit() {
        val bitmap = Bitmap.createBitmap(8, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            setPixel(0, 0, Color.BLACK) // leftmost pixel -> MSB of the single data byte
        }

        val command = EscPosCommands.rasterImage(bitmap)
        val dataByte = command[8].toInt() and 0xFF

        assertEquals(0x80, dataByte) // only the MSB set
    }

    @Test
    fun rasterImage_tallBitmapIsSplitIntoBoundedBands() {
        // A single GS v 0 command for a document this tall risks overflowing a cheap thermal
        // printer's internal image buffer on real hardware (client: "الطابعة ما عم تشتغل") — taller
        // than 240 rows must come out as more than one GS v 0 command, each individually bounded.
        val height = 500
        val bitmap = Bitmap.createBitmap(8, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

        val command = EscPosCommands.rasterImage(bitmap)

        var offset = 0
        var totalHeight = 0
        var bandCount = 0
        while (offset < command.size) {
            assertEquals(0x1D, command[offset].toInt() and 0xFF)
            assertEquals(0x76, command[offset + 1].toInt() and 0xFF)
            assertEquals(0x30, command[offset + 2].toInt() and 0xFF)
            val bandHeight = (command[offset + 6].toInt() and 0xFF) or ((command[offset + 7].toInt() and 0xFF) shl 8)
            assertTrue(bandHeight in 1..240)
            totalHeight += bandHeight
            bandCount++
            offset += 8 + 1 * bandHeight // widthBytes = 1 for an 8px-wide bitmap
        }

        assertEquals(height, totalHeight)
        assertTrue(bandCount > 1)
    }
}
