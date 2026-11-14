package com.hesham.pos.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// #3867ae is the primary blue used consistently across Customers/Inventory/Settings/Category
// frames; the Home screen's baked button graphics use a one-off #243FA2 that doesn't match
// anywhere else in the file, so #3867ae wins as the real brand color (fixed 2026-11-14, Phase 2).
val BrandBlue = Color(0xFF3867AE)      // primary buttons
val White = Color(0xFFFFFFFF)
val TextPrimary = Color(0xFF111111)
val TextSecondary = Color(0xFF6B7280)
val SurfaceMuted = Color(0xFFF5F5F5)   // input / card backgrounds
val Divider = Color(0xFFE5E7EB)
val Danger = Color(0xFFF1090D)         // delete buttons across Customer/Item cards
val SaveNavy = Color(0xFF3B4560)       // "حفظ" (save) button on new/edit forms
val FieldBorder = Color(0xFFE1E1E1)
val LabelPillBackground = Color(0x3B7294EA) // rgba(114,148,234,0.23), label pills + table header row
val BalanceDebt = Color(0xFFF70B0F)    // customer balance when they owe money
val BalanceCredit = Color(0xFF159A45)  // customer balance when paid/credit
