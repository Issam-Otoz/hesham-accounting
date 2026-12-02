package com.hesham.pos.core.ui

import com.hesham.pos.core.domain.Money
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * USD amounts display thousand-grouped with up to 3 decimals, trailing zero decimals dropped —
 * e.g. "500,000" not "500000.000", "5.25" not "5.250". Client feedback: no padding zeros, commas
 * only where they're actually needed for readability (large numbers), not just because a value
 * happens to be a whole number. A new [DecimalFormat] per call since it isn't thread-safe and this
 * can be invoked from background coroutines (print rendering) concurrently with the UI thread.
 */
fun Money.formatUsd(): String {
    val formatter = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.US))
    return formatter.format(amount.setScale(3, RoundingMode.HALF_UP))
}

fun Instant.formatDate(): String = dateFormatter.format(this.atZone(ZoneId.systemDefault()))
