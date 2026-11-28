package com.hesham.pos.feature.reports

import com.hesham.pos.core.domain.Money
import java.time.Instant

/** One matching sales-invoice line; Sales and Profit reports share this row (same join, different display). */
data class SalesLineReportRow(
    val date: Instant,
    val invoiceNumber: String,
    val customerName: String,
    val itemName: String,
    val categoryId: Long,
    val qty: Int,
    val unitPrice: Money,
    val lineTotal: Money,
    val avgCost: Money,
) {
    val profit: Money get() = (unitPrice - avgCost) * qty.toBigDecimal()
}

data class InventoryReportRow(
    val itemCode: String,
    val itemName: String,
    val categoryName: String,
    val qtyOnHand: Int,
    val avgCost: Money,
    val totalCost: Money,
)

data class DebtReportRow(
    val customerCode: String,
    val customerName: String,
    val debt: Money,
)
