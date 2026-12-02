package com.hesham.pos.feature.purchases

import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class PurchaseLineDetail(
    val line: PurchaseLineEntity,
    val invoice: PurchaseInvoiceEntity,
    val item: ItemEntity,
)

class PurchasesRepository @Inject constructor(
    private val database: AppDatabase,
    private val purchaseInvoiceDao: PurchaseInvoiceDao,
    private val documentSequenceDao: DocumentSequenceDao,
    private val itemDao: ItemDao,
    private val salesInvoiceDao: SalesInvoiceDao,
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
        return PurchaseLineDetail(line, invoice, item)
    }

    /**
     * Any purchase — not just the most recent — can now be edited/deleted (client feedback:
     * "اجعلهن قابل للتعديل دوما"). [recomputeAvgCost] replays the item's full movement history
     * afterward instead of the old incremental revert-then-reapply step, which only worked for the
     * latest purchase.
     */
    suspend fun deletePurchase(lineId: Long): Boolean = database.withTransaction {
        val line = purchaseInvoiceDao.getLineById(lineId) ?: return@withTransaction false
        val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return@withTransaction false
        val item = itemDao.getById(line.itemId) ?: return@withTransaction false

        purchaseInvoiceDao.deleteInvoice(invoice)
        val newAvgCost = recomputeAvgCost(item)
        itemDao.adjustQtyAndAvgCost(item.id, -line.qty, newAvgCost, Instant.now().toEpochMilli())
        true
    }

    suspend fun updatePurchase(lineId: Long, newQty: Int, newUnitCost: Money, newDate: Instant): Boolean =
        database.withTransaction {
            val line = purchaseInvoiceDao.getLineById(lineId) ?: return@withTransaction false
            val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return@withTransaction false
            val item = itemDao.getById(line.itemId) ?: return@withTransaction false

            val newLineTotal = newUnitCost * newQty.toBigDecimal()
            purchaseInvoiceDao.updateInvoice(invoice.copy(date = newDate, totalCost = newLineTotal))
            purchaseInvoiceDao.updateLine(line.copy(qty = newQty, unitCost = newUnitCost))

            val newAvgCost = recomputeAvgCost(item)
            val newTotalQty = item.qtyOnHand - line.qty + newQty
            itemDao.update(item.copy(qtyOnHand = newTotalQty, avgCost = newAvgCost, lastMovementAt = newDate))
            true
        }

    /**
     * Recomputes [ItemEntity.avgCost] from scratch by replaying every purchase for [item]
     * chronologically, tracking qty-on-hand through interleaved sales (a sale draws down qty but
     * doesn't itself change avgCost, same as [createPurchase]'s running weighted average). This is
     * what makes editing/deleting *any* purchase safe, not just the latest one.
     *
     * Approximation: [ItemEntity.openingQty]'s own cost basis isn't separately recorded anywhere
     * (only the live, continuously-overwritten avgCost is, and this function's whole point is that
     * value is no longer trustworthy once a historical purchase changes) — it's folded into the
     * replay at the *oldest* purchase's unit cost as a reasonable stand-in, not a recovered
     * historical fact. Items with zero purchases never reach here: with 0-1 purchases, editing
     * already worked as before this change.
     */
    private suspend fun recomputeAvgCost(item: ItemEntity): Money {
        val purchaseLines = purchaseInvoiceDao.observeLinesForItem(item.id).first()
        val purchases = purchaseLines.mapNotNull { line ->
            val invoice = purchaseInvoiceDao.getById(line.purchaseId) ?: return@mapNotNull null
            Movement.Purchase(invoice.date, line.qty, line.unitCost)
        }
        if (purchases.isEmpty()) return item.avgCost

        val saleLines = salesInvoiceDao.observeLinesForItem(item.id).first()
        val sales = saleLines.mapNotNull { line ->
            val invoice = salesInvoiceDao.getById(line.invoiceId) ?: return@mapNotNull null
            Movement.Sale(invoice.date, line.qty)
        }

        val oldestPurchaseCost = purchases.minBy { it.date }.unitCost
        var qty = item.openingQty
        var avgCost = oldestPurchaseCost
        (purchases + sales).sortedBy { it.date }.forEach { movement ->
            when (movement) {
                is Movement.Purchase -> {
                    val newQty = qty + movement.qty
                    avgCost = if (newQty <= 0) {
                        movement.unitCost
                    } else {
                        (avgCost * qty.toBigDecimal() + movement.unitCost * movement.qty.toBigDecimal()) / Money(BigDecimal(newQty))
                    }
                    qty = newQty
                }
                is Movement.Sale -> qty -= movement.qty
            }
        }
        return avgCost
    }

    private sealed class Movement(val date: Instant) {
        class Purchase(date: Instant, val qty: Int, val unitCost: Money) : Movement(date)
        class Sale(date: Instant, val qty: Int) : Movement(date)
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
