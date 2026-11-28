package com.hesham.pos.core.printing.escpos

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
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
}
