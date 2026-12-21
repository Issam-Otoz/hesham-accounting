package com.hesham.pos.core.ui

import com.hesham.pos.core.domain.toSyp
import com.hesham.pos.core.domain.PaymentCurrency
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
 *
 * Negative values are parenthesized, e.g. "(5)" rather than "-5" — the standard accounting
 * convention, and also a deliberate workaround: a bare minus sign in an RTL paragraph (Arabic
 * label text concatenated with the number, e.g. "الرصيد بعد السند : -595") gets mirrored to the
 * far side by this device's text renderer ("595-"), which looked exactly like a sign/arithmetic
 * bug to the client. Unicode bidi-control characters (a leading LRM, or a full LRI...PDI isolate)
 * were tried first and confirmed NOT to fix it here via live on-device repro — both still rendered
 * "595-" once the number was concatenated after Arabic label text in the same paragraph (an
 * isolated table cell with no label text was already fine either way). Parentheses sidestep the
 * problem entirely: unlike "-", "(" and ")" are Unicode *mirrored* characters, so whatever
 * repositioning the bidi algorithm does to them, the renderer also swaps their glyphs to match —
 * "(" always renders as the visual open-paren and ")" as the visual close-paren, keeping the
 * digits correctly enclosed no matter which direction surrounds them.
 */
fun Money.formatUsd(): String {
    val formatter = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.US))
    val formatted = formatter.format(amount.abs().setScale(3, RoundingMode.HALF_UP))
    return if (amount.signum() < 0) "($formatted)" else formatted
}

/** Syrian pounds: whole numbers only, thousand-grouped, negatives parenthesized like [formatUsd]. */
fun Money.formatSyp(): String {
    val formatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    val formatted = formatter.format(amount.abs().setScale(0, RoundingMode.HALF_UP))
    return if (amount.signum() < 0) "($formatted)" else formatted
}

/**
 * A stored dollar amount as the customer should see it on a document in [currency]: unchanged
 * for USD, converted to whole pounds at the document's own [rate] for SYP.
 */
fun Money.formatFor(currency: PaymentCurrency, rate: Money): String =
    if (currency == PaymentCurrency.SYP && rate > Money.ZERO) toSyp(rate).formatSyp() else formatUsd()

fun Instant.formatDate(): String = dateFormatter.format(this.atZone(ZoneId.systemDefault()))

/** Client: "كل الارقام بالبرنامج يكون فيها فواصل" — thousand-grouped display for a plain integer
 * quantity (no decimals, unlike [formatUsd]). Display-only, same as [formatUsd] — never used on an
 * editable text-field input. */
fun Int.formatQty(): String = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US)).format(this)
