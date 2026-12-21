package com.hesham.pos.feature.inventory

import com.hesham.pos.core.database.dao.EntityCodeSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.EntityCodeSequenceEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class ItemsRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val entityCodeSequenceDao: EntityCodeSequenceDao,
    private val salesInvoiceDao: SalesInvoiceDao,
    private val purchaseInvoiceDao: PurchaseInvoiceDao,
) {
    fun observe(query: String): Flow<List<ItemEntity>> =
        if (query.isBlank()) itemDao.observeAll() else itemDao.search(query)

    suspend fun getById(id: Long): ItemEntity? = itemDao.getById(id)

    fun observeById(id: Long): Flow<ItemEntity?> = itemDao.observeById(id)

    /** Sales and purchase lines for the item, merged and sorted newest-first (designer note 33:1542). */
    fun observeMovement(itemId: Long): Flow<List<MovementEntry>> = combine(
        salesInvoiceDao.observeLinesForItem(itemId),
        purchaseInvoiceDao.observeLinesForItem(itemId),
    ) { saleLines, purchaseLines -> saleLines to purchaseLines }
        .map { (saleLines, purchaseLines) ->
            val sales = saleLines.map { line ->
                val invoice = salesInvoiceDao.getById(line.invoiceId)
                MovementEntry.SaleEntry(
                    date = invoice?.date ?: java.time.Instant.EPOCH,
                    docNumber = invoice?.number.orEmpty(),
                    qty = line.qty,
                    price = line.unitPriceUsd,
                    invoiceId = line.invoiceId,
                )
            }
            val purchases = purchaseLines.map { line ->
                val purchase = purchaseInvoiceDao.getById(line.purchaseId)
                MovementEntry.PurchaseEntry(
                    date = purchase?.date ?: java.time.Instant.EPOCH,
                    docNumber = purchase?.number.orEmpty(),
                    qty = line.qty,
                    lineId = line.id,
                )
            }
            (sales + purchases).sortedByDescending { it.date }
        }

    /** Non-consuming suggestion for a new item's code, e.g. "0W0001" — the user can freely overwrite it. */
    suspend fun previewNextCode(): String {
        val next = (entityCodeSequenceDao.lastSeq(EntityCodeSequenceEntity.ITEM) ?: 0) + 1
        return "0W${next.toString().padStart(4, '0')}"
    }

    suspend fun isCodeTaken(code: String): Boolean = itemDao.getByCode(code) != null

    suspend fun create(
        code: String,
        name: String,
        partNumber: String?,
        categoryId: Long,
        avgCost: Money,
        openingQty: Int,
        lowStockThreshold: Int,
        price1: Money,
        price2: Money,
        price3: Money,
        imagePath: String?,
    ): Long {
        return itemDao.insert(
            ItemEntity(
                code = code,
                partNumber = partNumber,
                name = name,
                categoryId = categoryId,
                avgCost = avgCost,
                price1 = price1,
                price2 = price2,
                price3 = price3,
                qtyOnHand = openingQty,
                lowStockThreshold = lowStockThreshold,
                openingQty = openingQty,
                imagePath = imagePath,
                lastMovementAt = null,
            ),
        )
    }

    suspend fun update(
        item: ItemEntity,
        name: String,
        partNumber: String?,
        categoryId: Long,
        avgCost: Money,
        openingQty: Int,
        lowStockThreshold: Int,
        price1: Money,
        price2: Money,
        price3: Money,
        imagePath: String?,
    ) {
        // Client: "بعد اضافة القطعة و اضافة الرصيد الافتتاحي والحفظ، لا يتم التعديل على الرصيد
        // الافتتاحي" — the edit form showed the field but this update silently dropped it. The
        // opening balance is already baked into qtyOnHand (create() seeds it from openingQty), so
        // changing it shifts stock on hand by the same difference, leaving every sale/purchase
        // movement since then intact.
        val openingDelta = openingQty - item.openingQty
        itemDao.update(
            item.copy(
                name = name,
                partNumber = partNumber,
                categoryId = categoryId,
                avgCost = avgCost,
                openingQty = openingQty,
                qtyOnHand = item.qtyOnHand + openingDelta,
                lowStockThreshold = lowStockThreshold,
                price1 = price1,
                price2 = price2,
                price3 = price3,
                imagePath = imagePath,
            ),
        )
    }

    suspend fun delete(item: ItemEntity) {
        itemDao.delete(item)
    }
}
