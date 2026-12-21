package com.hesham.pos.core.designsystem.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Shows "1500000" as "1,500,000" while it is being typed, like a calculator — display only: the
 * field's real value (what the ViewModel receives and parses) never contains the commas, so no
 * parsing code has to know about them. Only the integer part is grouped; anything that is not a
 * plain non-negative number (empty, already formatted, a stray character) is shown untouched.
 */
object ThousandSeparatorTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val grouped = group(raw) ?: return TransformedText(text, OffsetMapping.Identity)
        val integerLength = integerLength(raw)

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                offset + separatorsBefore(offset.coerceAtMost(integerLength), integerLength)

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, grouped.length)
                return clamped - grouped.take(clamped).count { it == SEPARATOR }
            }
        }
        return TransformedText(AnnotatedString(grouped), mapping)
    }

    /** Returns null when [raw] should be displayed as-is. */
    fun group(raw: String): String? {
        val integerLength = integerLength(raw)
        if (integerLength <= GROUP_SIZE) return null
        val fraction = raw.substring(integerLength)
        val isPlainNumber = raw.take(integerLength).all { it in '0'..'9' } &&
            (fraction.isEmpty() || (fraction[0] == '.' && fraction.drop(1).all { it in '0'..'9' }))
        if (!isPlainNumber) return null
        return buildString(raw.length + integerLength / GROUP_SIZE) {
            for (i in 0 until integerLength) {
                if (i > 0 && (integerLength - i) % GROUP_SIZE == 0) append(SEPARATOR)
                append(raw[i])
            }
            append(fraction)
        }
    }

    private fun integerLength(raw: String): Int = raw.indexOf('.').let { if (it < 0) raw.length else it }

    /** Separators drawn to the left of the cursor sitting at original [offset] (≤ [integerLength]). */
    private fun separatorsBefore(offset: Int, integerLength: Int): Int {
        if (offset <= 0) return 0
        // A separator precedes digit i (0 < i < integerLength) when (integerLength - i) % 3 == 0.
        // Counting i in 1..min(offset, integerLength - 1) keeps the cursor after a separator
        // rather than before it, so typing/deleting at a group boundary behaves naturally.
        val last = minOf(offset, integerLength - 1)
        var count = 0
        for (i in 1..last) if ((integerLength - i) % GROUP_SIZE == 0) count++
        return count
    }

    private const val SEPARATOR = ','
    private const val GROUP_SIZE = 3
}
