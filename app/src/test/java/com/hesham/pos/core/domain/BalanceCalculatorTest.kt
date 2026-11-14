package com.hesham.pos.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceCalculatorTest {

    @Test
    fun `invoice debt increases balance`() {
        val result = BalanceCalculator.afterInvoice(previousBalance = Money.of("50"), invoiceDebt = Money.of("25"))
        assertEquals(0, result.amount.compareTo(Money.of("75").amount))
    }

    @Test
    fun `receipt decreases balance`() {
        val result = BalanceCalculator.afterReceipt(previousBalance = Money.of("75"), receiptAmount = Money.of("25"))
        assertEquals(0, result.amount.compareTo(Money.of("50").amount))
    }

    @Test
    fun `receipt can take balance negative when customer overpays`() {
        val result = BalanceCalculator.afterReceipt(previousBalance = Money.of("10"), receiptAmount = Money.of("30"))
        assertEquals(0, result.amount.compareTo(Money.of("-20").amount))
    }

    @Test
    fun `sequence of documents composes left to right`() {
        var balance = Money.ZERO
        balance = BalanceCalculator.afterInvoice(balance, Money.of("100"))
        balance = BalanceCalculator.afterReceipt(balance, Money.of("40"))
        balance = BalanceCalculator.afterInvoice(balance, Money.of("20"))
        assertEquals(0, balance.amount.compareTo(Money.of("80").amount))
    }
}
