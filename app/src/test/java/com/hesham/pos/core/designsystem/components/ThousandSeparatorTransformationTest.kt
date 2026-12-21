package com.hesham.pos.core.designsystem.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThousandSeparatorTransformationTest {

    private fun shown(raw: String): String = ThousandSeparatorTransformation.filter(AnnotatedString(raw)).text.text

    @Test
    fun `groups the integer part in threes`() {
        assertEquals("1,000", shown("1000"))
        assertEquals("15,600", shown("15600"))
        assertEquals("156,000", shown("156000"))
        assertEquals("88,888,888", shown("88888888"))
    }

    @Test
    fun `leaves short numbers alone`() {
        assertEquals("", shown(""))
        assertEquals("5", shown("5"))
        assertEquals("999", shown("999"))
        assertNull(ThousandSeparatorTransformation.group("999"))
    }

    @Test
    fun `never groups the decimals and tolerates a trailing dot`() {
        assertEquals("1,234.5678", shown("1234.5678"))
        assertEquals("1,234.", shown("1234."))
        assertEquals("0.123456", shown("0.123456"))
    }

    @Test
    fun `shows anything that is not a plain number untouched`() {
        assertEquals("1,234.5", shown("1,234.5")) // already formatted (read-only fields)
        assertEquals("(99.5)", shown("(99.5)"))
        assertEquals("-12345", shown("-12345"))
        assertEquals("12a456", shown("12a456"))
        assertEquals("1234.5.6", shown("1234.5.6"))
    }

    @Test
    fun `cursor offsets map both ways around the separators`() {
        val transformed = ThousandSeparatorTransformation.filter(AnnotatedString("1234567.89")) // 1,234,567.89
        val map = transformed.offsetMapping
        // original -> transformed
        assertEquals(0, map.originalToTransformed(0))
        assertEquals(2, map.originalToTransformed(1)) // after "1" -> after "1,"
        assertEquals(3, map.originalToTransformed(2))
        assertEquals(6, map.originalToTransformed(4)) // after "1234" -> after "1,234,"
        assertEquals(9, map.originalToTransformed(7)) // end of integer part
        assertEquals(12, map.originalToTransformed(10)) // end of text
        // transformed -> original
        assertEquals(0, map.transformedToOriginal(0))
        assertEquals(1, map.transformedToOriginal(1))
        assertEquals(1, map.transformedToOriginal(2))
        assertEquals(4, map.transformedToOriginal(6))
        assertEquals(7, map.transformedToOriginal(9))
        assertEquals(10, map.transformedToOriginal(12))
    }

    @Test
    fun `every original offset round-trips`() {
        for (raw in listOf("1000", "12345", "123456", "1234567", "9876543.21")) {
            val map = ThousandSeparatorTransformation.filter(AnnotatedString(raw)).offsetMapping
            for (offset in 0..raw.length) {
                assertEquals("$raw@$offset", offset, map.transformedToOriginal(map.originalToTransformed(offset)))
            }
        }
    }
}
