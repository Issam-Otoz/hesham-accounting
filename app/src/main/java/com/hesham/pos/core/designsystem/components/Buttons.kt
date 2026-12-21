package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Wide primary action (Figma: 338x56, r=10, 20sp semibold white). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        ShrinkToFitLabel(text)
    }
}

/**
 * Single-line button label that steps its font size down until it fits, instead of wrapping.
 *
 * Deliberately not `TextAutoSize`: on the client's own devices it rendered short labels wrong —
 * "دين" came out as a tiny "دي" and "تم" as "ت" (never reproduced on the API 36 emulator). The
 * symptom fits a wrap-content Text being laid out in exactly its own measured width while the
 * platform line breaker disagrees with that measurement by a fraction for joined Arabic letters:
 * the last letter drops to a second line, auto-size reads that as "doesn't fit", shrinks to its
 * minimum and clips line two. `softWrap = false` takes line breaking out of the picture, so a
 * label that fits is always drawn whole and only one genuinely wider than the button is shrunk.
 */
@Composable
private fun ShrinkToFitLabel(text: String) {
    val style = MaterialTheme.typography.labelLarge
    var fontSize by remember(text) { mutableStateOf(style.fontSize) }
    var settled by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = style,
        fontSize = fontSize,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSize.value > MIN_LABEL_SP) {
                fontSize = (fontSize.value - 1f).sp
            } else {
                settled = true
            }
        },
        // Hidden until the size search ends, so the label never visibly "steps" down.
        modifier = Modifier.drawWithContent { if (settled) drawContent() },
    )
}

private const val MIN_LABEL_SP = 11f

/** Square primary tile (Figma: 159x111, r=15). */
@Composable
fun PrimaryTile(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(111.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}
