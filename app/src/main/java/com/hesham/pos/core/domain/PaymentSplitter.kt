package com.hesham.pos.core.domain

/**
 * Sales invoice payment auto-fill rules (designer note, Figma node 33:1532):
 * pressing "cash USD" or "debt" fills that field with the full total and clears the rest;
 * cash SYP is locked until a conversion rate is entered; manual entry always leaves the
 * remainder of the total in debt.
 */
object PaymentSplitter {

    data class Split(
        val cashUsd: Money = Money.ZERO,
        val cashSyp: Money = Money.ZERO,
        val debtUsd: Money = Money.ZERO,
    )

    fun isSypEditable(conversionRate: Money?): Boolean =
        conversionRate != null && conversionRate > Money.ZERO

    fun fillFullCashUsd(total: Money): Split = Split(cashUsd = total)

    fun fillFullDebt(total: Money): Split = Split(debtUsd = total)

    /** No-op (empty split) if no conversion rate has been entered yet — SYP stays locked. */
    fun fillFullCashSyp(total: Money, conversionRate: Money?): Split =
        if (isSypEditable(conversionRate)) Split(cashSyp = total * conversionRate!!.amount) else Split()

    /**
     * Recomputes the split after the user manually edits [cashUsd] and/or [cashSyp];
     * [Split.debtUsd] absorbs whatever remains of [total] — negative when the customer pays more
     * than the total, which [applies as a credit][com.hesham.pos.core.domain.BalanceCalculator.afterInvoice]
     * to their balance instead of being discarded (client feedback: an overpayment must stay on the
     * customer's account, not vanish).
     */
    fun manualEntry(total: Money, cashUsd: Money, cashSyp: Money, conversionRate: Money?): Split {
        val cashSypAsUsd = if (isSypEditable(conversionRate)) cashSyp / conversionRate!! else Money.ZERO
        val debt = total - cashUsd - cashSypAsUsd
        return Split(cashUsd, cashSyp, debt)
    }

    /**
     * Same as [manualEntry], for the Payment screen's current input model: the SYP field is typed
     * as [cashSypUsdValue] — the DOLLAR value of the part the customer settles in Syrian pounds —
     * and [Split.cashSyp] is the pounds to collect for it (value × rate). Debt is taken straight
     * from the dollar figures, so it never picks up a rounding error from converting to pounds and
     * back. Without a usable rate the SYP part is ignored entirely, like [manualEntry].
     */
    fun manualEntryUsdValue(total: Money, cashUsd: Money, cashSypUsdValue: Money, conversionRate: Money?): Split {
        if (conversionRate == null || !isSypEditable(conversionRate)) {
            return Split(cashUsd = cashUsd, debtUsd = total - cashUsd)
        }
        return Split(
            cashUsd = cashUsd,
            cashSyp = cashSypUsdValue * conversionRate.amount,
            debtUsd = total - cashUsd - cashSypUsdValue,
        )
    }
}
