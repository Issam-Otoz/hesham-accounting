package com.hesham.pos.core.designsystem.components

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hesham.pos.core.designsystem.theme.FieldBorder
import com.hesham.pos.core.designsystem.theme.LabelPillBackground

private val FieldShape = RoundedCornerShape(12.dp)
private val StepperPillBorder = Color(0xFFB3B3B3) // Figma node 1:106's card/pill border, not used elsewhere yet
private val StepperPillFill = Color(0xFFD9D9D9) // Figma node 1:106's qty-stepper pill background

/**
 * A single new/edit form field: input on one side, its label pill on the other, matching the
 * Figma new/edit forms (customer, item, category). The content lambda renders first so it ends
 * up on the visual "start" side, matching Figma's higher-x = input side under RTL mirroring.
 */
@Composable
fun LabeledField(
    label: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 110.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                content()
            }
        }
        LabelPill(label, modifier = Modifier.width(labelWidth))
    }
}

@Composable
fun LabelPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(58.dp)
            .background(LabelPillBackground, FieldShape)
            .border(BorderStroke(2.dp, FieldBorder), FieldShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    numeric: Boolean = false,
    // Client: numbers must show thousand separators while being typed, like a calculator. On by
    // default for every numeric field; switch off for digits that are not an amount (phone number).
    groupThousands: Boolean = numeric,
    singleLine: Boolean = true,
    password: Boolean = false,
    placeholder: String? = null,
    clearOnFocus: Boolean = false,
    shape: Shape = FieldShape,
    textAlign: TextAlign? = null,
) {
    // Tracks whether the *previous* recomposition was unfocused, so the clear fires exactly once per
    // tap-in rather than on every recomposition while focused (which would wipe a value the user is
    // actively typing). A tap's own cursor-positioning logic runs in the same pass as onFocusChanged,
    // so trying to also fix the cursor/selection there (e.g. "select all") loses that race — clearing
    // the value outright sidesteps it, and matches the client's literal ask anyway.
    var wasFocused by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (clearOnFocus) {
            modifier.onFocusChanged { focusState ->
                // Client feedback: tapping a qty/price field should clear the way for typing a new
                // number instead of making the user manually delete the old one first
                // ("عند الكبس فضي الفراغ لكتابة الرقم").
                if (focusState.isFocused && !wasFocused && value.isNotEmpty()) onValueChange("")
                wasFocused = focusState.isFocused
            }
        } else {
            modifier
        },
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        shape = shape,
        textStyle = when {
            // A number is left-to-right text even in an Arabic screen. Left as an RTL paragraph,
            // the caret after the last typed digit is drawn at the paragraph's end — the far LEFT
            // of the number — so it looks like typing happens at the wrong end. Forcing LTR puts
            // the caret right after the last digit; Right alignment keeps the number where it
            // was (the RTL start side) unless the caller asked for something else.
            numeric && !password -> LocalTextStyle.current.copy(
                textDirection = TextDirection.Ltr,
                textAlign = textAlign ?: if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
            )
            textAlign != null -> LocalTextStyle.current.copy(textAlign = textAlign)
            else -> LocalTextStyle.current
        },
        placeholder = placeholder?.let { { Text(it) } },
        visualTransformation = when {
            password -> PasswordVisualTransformation()
            groupThousands -> ThousandSeparatorTransformation
            else -> VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.NumberPassword else if (numeric) KeyboardType.Number else KeyboardType.Text,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = FieldBorder,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

/**
 * Pill-shaped qty stepper matching Figma node 1:106 (Items grid): a single rounded pill — not
 * separate +/− buttons flanking a bordered field — with a borderless, centered number in the
 * middle, wide enough to show at least three digits together without clipping (client feedback:
 * "الفراغ تبع العدد بده يكون اوسع ليسع ثلاث خانات سوا"). Manual entry clears any existing value on
 * first focus, same reasoning as [AppTextField]'s `clearOnFocus`, so the field never shows a
 * leftover "0" the client has to delete by hand first.
 */
@Composable
fun QuantityStepper(
    value: String,
    onValueChange: (String) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var wasFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)

    // Figma shows "−" on the visual left and "+" on the visual right of the pill — in this RTL
    // app a Row's first child lands on the right, so "+" (not "−") must come first in code to
    // land on the right and match that reference exactly.
    Row(
        modifier = modifier
            .height(36.dp)
            .background(StepperPillFill, shape)
            .border(BorderStroke(1.dp, StepperPillBorder), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton(text = "+", onClick = onIncrement)
        StepperDivider()
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused && !wasFocused && value.isNotEmpty()) onValueChange("")
                        wasFocused = focusState.isFocused
                    },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, textDirection = TextDirection.Ltr),
                visualTransformation = ThousandSeparatorTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        StepperDivider()
        StepperButton(text = "-", onClick = onDecrement)
    }
}

@Composable
private fun StepperButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(36.dp)
            .fillMaxHeight()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StepperDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight(0.6f)
            .background(StepperPillBorder),
    )
}

/** Read-only display for a system-generated value, e.g. the next customer/item code. */
@Composable
fun ReadOnlyValuePill(value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .border(BorderStroke(2.dp, FieldBorder), FieldShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
