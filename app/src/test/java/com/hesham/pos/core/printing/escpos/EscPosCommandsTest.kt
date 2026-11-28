package com.hesham.pos.core.printing.escpos

import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** Covers the pure byte-building commands only — [EscPosCommands.rasterImage] needs a real android.graphics.Bitmap and is instrumented-tested instead. */
class EscPosCommandsTest {

    @Test
    fun `init sends ESC @`() {
        assertArrayEquals(byteArrayOf(0x1B, 0x40), EscPosCommands.init())
    }

    @Test
    fun `feed sends ESC d n with the line count`() {
        assertArrayEquals(byteArrayOf(0x1B, 0x64, 5), EscPosCommands.feed(5))
    }

    @Test
    fun `cutFull sends GS V 0`() {
        assertArrayEquals(byteArrayOf(0x1D, 0x56, 0x00), EscPosCommands.cutFull())
    }
}
