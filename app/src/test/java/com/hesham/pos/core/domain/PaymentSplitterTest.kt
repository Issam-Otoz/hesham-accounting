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
}
