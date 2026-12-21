package com.hesham.pos.feature.receipts

import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentCurrency
import com.hesham.pos.core.domain.toSyp
import com.hesham.pos.core.ui.formatFor
import com.hesham.pos.core.ui.formatSyp
import org.junit.Assert.assertEquals
import org.junit.Test

class SypModeTest {

    @Test
    fun toSyp_roundsToWholePounds() {
        assertEquals(Money.of("130000"), Money.of("10").toSyp(Money.of("13000")))
        assertEquals(Money.of("1"), Money.of("0.0000769231").toSyp(Money.of("13000")))
    }

    @Test
    fun formatSyp_groupsThousandsWithoutDecimals() {
        assertEquals("1,300,000", Money.of("1300000.4").formatSyp())
        assertEquals("(2,500)", Money.of("-2500").formatSyp())
    }

    @Test
    fun formatFor_usdUnchanged_sypConvertedAtDocumentRate() {
        assertEquals("20", Money.of("20").formatFor(PaymentCurrency.USD, Money.of("13000")))
        assertEquals("260,000", Money.of("20").formatFor(PaymentCurrency.SYP, Money.of("13000")))
        // SYP document without a rate falls back to dollars rather than showing 0.
        assertEquals("20", Money.of("20").formatFor(PaymentCurrency.SYP, Money.ZERO))
    }

    @Test
    fun dollarReceipt_sypFieldIsTypedInDollars() {
        val inputs = ReceiptCashInputs(PaymentCurrency.USD, usdInput = "5", rateInput = "13000", sypFieldInput = "10")
        assertEquals(Money.of("5"), inputs.amountUsd)
        assertEquals(Money.of("130000"), inputs.amountSyp)
        assertEquals(Money.of("13000"), inputs.conversionRate)
    }

    @Test
    fun dollarReceipt_sypFieldNeedsRate() {
        val inputs = ReceiptCashInputs(PaymentCurrency.USD, usdInput = "5", rateInput = "", sypFieldInput = "10")
        assertEquals(false, inputs.isSypEnabled)
        assertEquals(Money.ZERO, inputs.amountSyp)
    }

    @Test
    fun dollarReceiptEdit_untouchedFieldKeepsStoredPounds() {
        val preloaded = PreloadedReceiptSyp(fieldInput = "7.692", rateInput = "13000", syp = Money.of("100000"))
        val inputs = ReceiptCashInputs(PaymentCurrency.USD, "0", "13000", "7.692", preloaded)
        assertEquals(Money.of("100000"), inputs.amountSyp)
    }

    @Test
    fun poundsReceipt_hasNoDollarPart_andSypIsTypedInPounds() {
        val inputs = ReceiptCashInputs(PaymentCurrency.SYP, usdInput = "5", rateInput = "13000", sypFieldInput = "260000")
        assertEquals(Money.ZERO, inputs.amountUsd)
        assertEquals(Money.of("260000"), inputs.amountSyp)
    }
}
