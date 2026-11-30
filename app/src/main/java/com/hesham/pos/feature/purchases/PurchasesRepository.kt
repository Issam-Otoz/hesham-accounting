package com.hesham.pos.feature.purchases

import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.entities.ItemEntity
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

/**
 * [isLatest] is true only when this is the most-recently-dated purchase for [item] — editing or
 * deleting any earlier purchase would require replaying every weighted-average step since (the
 * running avgCost is overwritten in place with no historical snapshot kept per purchase), which
 * this simple moving-average costing model doesn't support. The UI disables edit/delete otherwise.
 */
data class PurchaseLineDetail(
    val line: PurchaseLineEntity,
    val invoice: PurchaseInvoiceEntity,
    val item: ItemEntity,
    val isLatest: Boolean,
)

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

    /** Live as-you-type suggestions (name/code/part-number match) for the new-purchase item-code field. */
    fun searchItems(query: String) = itemDao.search(query)

    suspend fun getLineDetail(lineId: Long): PurchaseLineDetail? {
        val line = purchaseInvoiceDao.getLineById(lineId) ?: return null
        val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return null
        val item = itemDao.getById(line.itemId) ?: return null
        val isLatest = purchaseInvoiceDao.latestLineIdForItem(line.itemId) == line.id
        return PurchaseLineDetail(line, invoice, item, isLatest)
    }

    /** Only the most-recently-dated purchase for its item can be deleted — see [PurchaseLineDetail.isLatest]. */
    suspend fun deletePurchase(lineId: Long): Boolean = database.withTransaction {
        val line = purchaseInvoiceDao.getLineById(lineId) ?: return@withTransaction false
        val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return@withTransaction false
        val item = itemDao.getById(line.itemId) ?: return@withTransaction false
        if (purchaseInvoiceDao.latestLineIdForItem(line.itemId) != line.id) return@withTransaction false

        val revertedAvgCost = reversedAvgCost(item, line)
        itemDao.adjustQtyAndAvgCost(item.id, -line.qty, revertedAvgCost, Instant.now().toEpochMilli())
        purchaseInvoiceDao.deleteInvoice(invoice)
        true
    }

    /** Only the most-recently-dated purchase for its item can be edited — see [PurchaseLineDetail.isLatest]. */
    suspend fun updatePurchase(lineId: Long, newQty: Int, newUnitCost: Money, newDate: Instant): Boolean =
        database.withTransaction {
            val line = purchaseInvoiceDao.getLineById(lineId) ?: return@withTransaction false
            val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return@withTransaction false
            val item = itemDao.getById(line.itemId) ?: return@withTransaction false
            if (purchaseInvoiceDao.latestLineIdForItem(line.itemId) != line.id) return@withTransaction false

            val priorQty = item.qtyOnHand - line.qty
            val revertedAvgCost = reversedAvgCost(item, line)
            val newLineTotal = newUnitCost * newQty.toBigDecimal()
            val newTotalQty = priorQty + newQty
            val newAvgCost = if (newTotalQty <= 0) {
                newUnitCost
            } else {
                (revertedAvgCost * priorQty.toBigDecimal() + newLineTotal) / Money(BigDecimal(newTotalQty))
            }

            itemDao.update(item.copy(qtyOnHand = newTotalQty, avgCost = newAvgCost, lastMovementAt = newDate))
            purchaseInvoiceDao.updateInvoice(invoice.copy(date = newDate, totalCost = newLineTotal))
            purchaseInvoiceDao.updateLine(line.copy(qty = newQty, unitCost = newUnitCost))
            true
        }

    /** Inverse of [createPurchase]'s weighted-average step; only meaningful when stock was positive before this purchase. */
    private fun reversedAvgCost(item: ItemEntity, line: PurchaseLineEntity): Money {
        val priorQty = item.qtyOnHand - line.qty
        if (priorQty <= 0) return item.avgCost
        val lineTotal = line.unitCost * line.qty.toBigDecimal()
        return (item.avgCost * item.qtyOnHand.toBigDecimal() - lineTotal) / Money(BigDecimal(priorQty))
    }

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
