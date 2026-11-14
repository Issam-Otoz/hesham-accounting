package com.hesham.pos.feature.sales

import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money

/** A line in the invoice being built: qty/price are live-editable before checkout. */
data class CartLine(
    val item: ItemEntity,
    val qty: Int,
    val unitPrice: Money,
) {
    val lineTotal: Money get() = unitPrice * qty.toBigDecimal()
}
