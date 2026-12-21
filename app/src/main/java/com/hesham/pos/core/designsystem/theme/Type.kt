package com.hesham.pos.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hesham.pos.R

/**
 * Cairo (SIL OFL) — a variable font, so one file serves every weight.
 * The Figma uses Inter, which has no Arabic glyphs; Cairo matches the
 * geometric, bold Arabic rendering seen in the design.
 */
val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Medium),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold),
)

private val base = Typography()

private fun TextStyle.cairo() = copy(fontFamily = CairoFontFamily)

val HeshamTypography = Typography(
    displayLarge = base.displayLarge.cairo(),
    displayMedium = base.displayMedium.cairo(),
    displaySmall = base.displaySmall.cairo(),
    headlineLarge = base.headlineLarge.cairo(),
    headlineMedium = base.headlineMedium.cairo(),
    headlineSmall = base.headlineSmall.cairo(),
    titleLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 32.sp,
    ),
    titleMedium = base.titleMedium.cairo().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.cairo(),
    bodyLarge = base.bodyLarge.cairo(),
    bodyMedium = base.bodyMedium.cairo(),
    bodySmall = base.bodySmall.cairo(),
    // Buttons in the design: 20px semibold, white. The design's -0.5 tracking is intentionally
    // not applied: Arabic letters join, so tracking only distorts the joins, and it is a likely
    // contributor to short labels being mis-measured on the client's devices (see ShrinkToFitLabel).
    labelLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = base.labelMedium.cairo(),
    labelSmall = base.labelSmall.cairo(),
)
