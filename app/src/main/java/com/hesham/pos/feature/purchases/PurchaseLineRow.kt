package com.hesham.pos.feature.purchases

import com.hesham.pos.core.domain.Money
import java.time.Instant

/** One flattened row of the Purchases table (Figma node 1:665 shows item-line, not invoice, grain. */
data class PurchaseLineRow(
    val lineId: Long,
    val purchaseNumber: String,
    val date: Instant,
    val itemName: String,
    val itemCode: String,
    val qty: Int,
    val unitCost: Money,
    val lineTotal: Money,
    val invoiceTotal: Money,
)
