package com.hesham.pos.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSplitterTest {

    private val total = Money.of("100")

    @Test
    fun `fillFullCashUsd fills cash usd and clears the rest`() {
        val split = PaymentSplitter.fillFullCashUsd(total)
        assertEquals(total, split.cashUsd)
        assertEquals(Money.ZERO, split.cashSyp)
        assertEquals(Money.ZERO, split.debtUsd)
    }

    @Test
    fun `fillFullDebt fills debt and clears the rest`() {
        val split = PaymentSplitter.fillFullDebt(total)
        assertEquals(Money.ZERO, split.cashUsd)
        assertEquals(Money.ZERO, split.cashSyp)
        assertEquals(total, split.debtUsd)
    }

    @Test
    fun `syp is not editable without a conversion rate`() {
        assertFalse(PaymentSplitter.isSypEditable(null))
        assertFalse(PaymentSplitter.isSypEditable(Money.ZERO))
    }

    @Test
    fun `syp is editable once a positive conversion rate is set`() {
        assertTrue(PaymentSplitter.isSypEditable(Money.of("15000")))
    }

    @Test
    fun `manual entry without conversion rate puts the remainder in debt`() {
        val split = PaymentSplitter.manualEntry(
            total = total,
            cashUsd = Money.of("30"),
            cashSyp = Money.ZERO,
            conversionRate = null,
        )
        assertEquals(Money.of("30"), split.cashUsd)
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("70").amount))
    }

    @Test
    fun `manual entry converts syp cash using the conversion rate before computing debt`() {
        // rate: 10,000 SYP per USD; 200,000 SYP cash == 20 USD
        val split = PaymentSplitter.manualEntry(
            total = total,
            cashUsd = Money.of("30"),
            cashSyp = Money.of("200000"),
            conversionRate = Money.of("10000"),
        )
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("50").amount))
    }

    @Test
    fun `manual entry ignores syp cash when conversion rate is not set`() {
        val split = PaymentSplitter.manualEntry(
            total = total,
            cashUsd = Money.of("30"),
            cashSyp = Money.of("200000"),
            conversionRate = null,
        )
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("70").amount))
    }

    @Test
    fun `manual entry leaves debt negative when overpaid, as a credit`() {
        val split = PaymentSplitter.manualEntry(
            total = total,
            cashUsd = Money.of("150"),
            cashSyp = Money.ZERO,
            conversionRate = null,
        )
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("-50").amount))
    }

    @Test
    fun `usd-value entry converts the syp part to pounds and keeps debt in exact dollars`() {
        // 1.25 USD of a 6.25 invoice settled in pounds at 15,525 → collect 19,406.25 SYP, 5 left as debt
        val split = PaymentSplitter.manualEntryUsdValue(
            total = Money.of("6.25"),
            cashUsd = Money.ZERO,
            cashSypUsdValue = Money.of("1.25"),
            conversionRate = Money.of("15525"),
        )
        assertEquals(0, split.cashSyp.amount.compareTo(Money.of("19406.25").amount))
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("5").amount))
    }

    @Test
    fun `usd-value entry combines dollar cash and the syp part`() {
        val split = PaymentSplitter.manualEntryUsdValue(
            total = total,
            cashUsd = Money.of("30"),
            cashSypUsdValue = Money.of("20"),
            conversionRate = Money.of("10000"),
        )
        assertEquals(0, split.cashSyp.amount.compareTo(Money.of("200000").amount))
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("50").amount))
    }

    @Test
    fun `usd-value entry ignores the syp part when no conversion rate is set`() {
        val split = PaymentSplitter.manualEntryUsdValue(
            total = total,
            cashUsd = Money.of("30"),
            cashSypUsdValue = Money.of("20"),
            conversionRate = null,
        )
        assertEquals(Money.ZERO, split.cashSyp)
        assertEquals(0, split.debtUsd.amount.compareTo(Money.of("70").amount))
    }
}
