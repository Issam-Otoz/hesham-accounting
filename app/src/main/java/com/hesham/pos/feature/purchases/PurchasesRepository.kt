package com.hesham.pos.feature.purchases

import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.entities.PurchaseInvoiceEntity
import com.hesham.pos.core.database.entities.PurchaseLineEntity
import com.hesham.pos.core.domain.DocumentType
import com.hesham.pos.core.domain.Money
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class PurchasesRepository @Inject constructor(
    private val database: AppDatabase,
    private val purchaseInvoiceDao: PurchaseInvoiceDao,
    private val documentSequenceDao: DocumentSequenceDao,
    private val itemDao: ItemDao,
) {
    /** Flattened per-line rows, newest first; the table itself is the detail view (no separate node exists). */
    fun observeRows(): Flow<List<PurchaseLineRow>> = combine(
        purchaseInvoiceDao.observeAll(),
        purchaseInvoiceDao.observeAllLines(),
        itemDao.observeAll(),
    ) { invoices, lines, items ->
        val invoicesById = invoices.associateBy { it.id }
        val itemsById = items.associateBy { it.id }
        lines.mapNotNull { line ->
            val invoice = invoicesById[line.purchaseId] ?: return@mapNotNull null
            val item = itemsById[line.itemId] ?: return@mapNotNull null
            PurchaseLineRow(
                lineId = line.id,
                purchaseNumber = invoice.number,
                date = invoice.date,
                itemName = item.name,
                itemCode = item.code,
                qty = line.qty,
                unitCost = line.unitCost,
                lineTotal = line.unitCost * line.qty.toBigDecimal(),
                invoiceTotal = invoice.totalCost,
            )
        }.sortedByDescending { it.date }
    }

    /** Designer note: "search here is by invoice number, item name, or item code." */
    fun search(query: String): Flow<List<PurchaseLineRow>> = observeRows().map { rows ->
        if (query.isBlank()) {
            rows
        } else {
            rows.filter {
                it.purchaseNumber.contains(query, ignoreCase = true) ||
                    it.itemName.contains(query, ignoreCase = true) ||
                    it.itemCode.contains(query, ignoreCase = true)
            }
        }
    }

    suspend fun getItemByCode(code: String) = itemDao.getByCode(code)

    /** Receives one item: records a single-line purchase invoice, grows stock, and reweights avgCost. */
    suspend fun createPurchase(itemId: Long, qty: Int, unitCost: Money, date: Instant): String =
        database.withTransaction {
            val item = requireNotNull(itemDao.getById(itemId)) { "Item $itemId not found" }
            val number = documentSequenceDao.nextNumber(
                DocumentType.PURCHASE_INVOICE,
                date.atZone(ZoneId.systemDefault()).toLocalDate(),
            )
            val lineTotal = unitCost * qty.toBigDecimal()

            purchaseInvoiceDao.insertWithLines(
                invoice = PurchaseInvoiceEntity(number = number, date = date, totalCost = lineTotal),
                lines = listOf(PurchaseLineEntity(purchaseId = 0, itemId = itemId, qty = qty, unitCost = unitCost)),
            )

            val totalQty = item.qtyOnHand + qty
            val newAvgCost = if (totalQty <= 0) {
                unitCost
            } else {
                (item.avgCost * item.qtyOnHand.toBigDecimal() + lineTotal) / Money(BigDecimal(totalQty))
            }
            itemDao.adjustQtyAndAvgCost(itemId, qty, newAvgCost, date.toEpochMilli())

            number
        }
}
