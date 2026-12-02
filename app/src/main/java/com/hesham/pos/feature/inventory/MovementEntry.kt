package com.hesham.pos.feature.inventory

import com.hesham.pos.core.domain.Money
import java.time.Instant

/**
 * One row of an item's movement history: a sales line (has a price) or a purchase line
 * (no sale price, per designer note 33:1542 - the price column stays empty for purchases).
 */
sealed interface MovementEntry {
    val date: Instant
    val docNumber: String
    val qty: Int
    val price: Money?

    data class SaleEntry(
        override val date: Instant,
        override val docNumber: String,
        override val qty: Int,
        override val price: Money?,
        val invoiceId: Long,
    ) : MovementEntry

    data class PurchaseEntry(
        override val date: Instant,
        override val docNumber: String,
        override val qty: Int,
        val lineId: Long,
    ) : MovementEntry {
        override val price: Money? = null
    }
}
