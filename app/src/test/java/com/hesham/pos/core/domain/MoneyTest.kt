package com.hesham.pos.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `plus adds amounts`() {
        assertEquals(Money.of("10.500"), Money.of("4.250") + Money.of("6.250"))
    }

    @Test
    fun `minus subtracts amounts`() {
        assertEquals(Money.of("2.000"), Money.of("5.000") - Money.of("3.000"))
    }

    @Test
    fun `div scales result instead of throwing on repeating decimals`() {
        val result = Money.of("10") / Money.of("3")
        assertEquals(0, result.amount.compareTo(Money.of("3.333333").amount))
    }

    @Test
    fun `div by zero throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            Money.of("1") / Money.ZERO
        }
    }

    @Test
    fun `compareTo treats differently-scaled equal amounts as equal`() {
        assertTrue(Money.of("1.0").compareTo(Money.of("1.00")) == 0)
    }

    @Test
    fun `coerceAtLeast returns minimum when below it`() {
        assertEquals(Money.ZERO, Money.of("-5").coerceAtLeast(Money.ZERO))
    }

    @Test
    fun `coerceAtLeast returns receiver when above minimum`() {
        assertEquals(Money.of("5"), Money.of("5").coerceAtLeast(Money.ZERO))
    }
}
