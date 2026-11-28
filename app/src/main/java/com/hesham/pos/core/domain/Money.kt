package com.hesham.pos.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Exact decimal money amount. Never use Double for money. */
@JvmInline
value class Money(val amount: BigDecimal) : Comparable<Money> {

    operator fun plus(other: Money) = Money(amount + other.amount)
    operator fun minus(other: Money) = Money(amount - other.amount)
    operator fun times(factor: BigDecimal) = Money(amount * factor)

    /** Scales to [DIVISION_SCALE] decimal places; callers round further for display. */
    operator fun div(divisor: Money): Money {
        require(divisor.amount.signum() != 0) { "Cannot divide by zero" }
        return Money(amount.divide(divisor.amount, DIVISION_SCALE, RoundingMode.HALF_UP))
    }

    override fun compareTo(other: Money): Int = amount.compareTo(other.amount)

    fun coerceAtLeast(minimum: Money): Money = if (this < minimum) minimum else this

    companion object {
        private const val DIVISION_SCALE = 6
        val ZERO = Money(BigDecimal.ZERO)

        fun of(value: String): Money = Money(BigDecimal(value.trim().ifBlank { "0" }))
    }
}
