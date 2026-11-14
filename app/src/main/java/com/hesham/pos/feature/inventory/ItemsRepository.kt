package com.hesham.pos.feature.inventory

import com.hesham.pos.core.database.dao.EntityCodeSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.entities.EntityCodeSequenceEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ItemsRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val entityCodeSequenceDao: EntityCodeSequenceDao,
) {
    fun observe(query: String): Flow<List<ItemEntity>> =
        if (query.isBlank()) itemDao.observeAll() else itemDao.search(query)

    suspend fun getById(id: Long): ItemEntity? = itemDao.getById(id)

    /** Non-consuming preview of the code the next new item will get, e.g. "0W0001". */
    suspend fun previewNextCode(): String {
        val next = (entityCodeSequenceDao.lastSeq(EntityCodeSequenceEntity.ITEM) ?: 0) + 1
        return "0W${next.toString().padStart(4, '0')}"
    }

    suspend fun create(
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
        val code = entityCodeSequenceDao.nextCode(EntityCodeSequenceEntity.ITEM, "0W")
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
        lowStockThreshold: Int,
        price1: Money,
        price2: Money,
        price3: Money,
        imagePath: String?,
    ) {
        itemDao.update(
            item.copy(
                name = name,
                partNumber = partNumber,
                categoryId = categoryId,
                avgCost = avgCost,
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
