package com.hesham.pos.feature.receipts

import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentCurrency
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.core.ui.formatFor
import java.math.BigDecimal

/**
 * The receipt cash fields, shared by New Receipt and Receipt Edit, in both currency modes:
 *
 * - Dollars: "نقد دولار", the rate, and "نقد سوري" typed as the DOLLAR value the customer pays
 *   in pounds (client: "نقد سوري ... تكون بتاخد دولار مو سوري ... مثل الدفع بالفاتورة، بس هون
 *   الدفع بسند القبض"), with the pounds to collect worked out from the rate.
 * - Pounds: no dollar field; "نقد سوري" is typed in pounds.
 *
 * Either way the receipt stores dollars in amountUsd and pounds in amountSyp, as before.
 */
data class ReceiptCashInputs(
    val currency: PaymentCurrency,
    val usdInput: String,
    val rateInput: String,
    val sypFieldInput: String,
    /** Editing a dollar-mode receipt: its stored pounds, reused unchanged while the SYP field
     * and rate are untouched (re-deriving them from a rounded dollar figure would drift). */
    val preloaded: PreloadedReceiptSyp? = null,
) {
    val isSypMode: Boolean get() = currency == PaymentCurrency.SYP
    val rate: Money? get() = rateInput.toMoneyOrNull()?.takeIf { PaymentSplitter.isSypEditable(it) }
    val isSypEnabled: Boolean get() = rate != null

    val amountUsd: Money get() = if (isSypMode) Money.ZERO else usdInput.toMoneyOrNull() ?: Money.ZERO

    /** Pounds collected — what amountSyp stores. */
    val amountSyp: Money
        get() {
            val typed = sypFieldInput.toMoneyOrNull() ?: return Money.ZERO
            if (isSypMode) return typed
            val rate = rate ?: return Money.ZERO
            preloaded?.let { if (it.fieldInput == sypFieldInput && it.rateInput == rateInput) return it.syp }
            return typed * rate.amount
        }

    val conversionRate: Money get() = rate ?: Money.ZERO
}

data class PreloadedReceiptSyp(val fieldInput: String, val rateInput: String, val syp: Money)

/** Dollar cash plus the pounds converted at the receipt's rate — the amount credited. */
val ReceiptEntity.totalUsd: Money
    get() = amountUsd + if (amountSyp > Money.ZERO && conversionRate > Money.ZERO) amountSyp / conversionRate else Money.ZERO

val ReceiptEntity.isSypMode: Boolean get() = currency == PaymentCurrency.SYP && conversionRate > Money.ZERO

/** A stored dollar amount on this receipt as the customer sees it (pounds for a pounds receipt). */
fun ReceiptEntity.amount(usd: Money): String = usd.formatFor(currency, conversionRate)

internal fun String.toMoneyOrNull(): Money? =
    if (isBlank()) null else runCatching { Money(BigDecimal(this)) }.getOrNull()
