package com.hesham.pos.feature.purchases

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The item avgCost field is overwritten in place with no historical snapshot per purchase, so
 * deleting/editing a purchase must mathematically invert the forward weighted-average step
 * ([PurchasesRepository.reversedAvgCost]) — these tests pin down that math and the "only the
 * most-recent purchase per item is editable/deletable" guard it depends on.
 */
@RunWith(AndroidJUnit4::class)
class PurchasesRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: PurchasesRepository
    private var itemId: Long = 0

    @Before
    fun setUp() = runTest {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PurchasesRepository(database, database.purchaseInvoiceDao(), database.documentSequenceDao(), database.itemDao())

        val categoryId = database.categoryDao().insert(CategoryEntity(name = "Test", imagePath = null))
        itemId = database.itemDao().insert(
            ItemEntity(
                code = "0W0001",
                partNumber = null,
                name = "Widget",
                categoryId = categoryId,
                avgCost = Money.of("2"),
                price1 = Money.of("5"),
                price2 = Money.of("5"),
                price3 = Money.of("5"),
                qtyOnHand = 10,
                lowStockThreshold = 0,
                openingQty = 10,
                imagePath = null,
                lastMovementAt = null,
            ),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun deletingTheOnlyPurchase_revertsQtyFully() = runTest {
        // Start from zero stock so the forward weighted-average math is simple to hand-verify.
        database.itemDao().update(database.itemDao().getById(itemId)!!.copy(qtyOnHand = 0, avgCost = Money.ZERO))

        val number = repository.createPurchase(itemId, qty = 10, unitCost = Money.of("5"), date = Instant.now())
        val afterCreate = database.itemDao().getById(itemId)!!
        assertEquals(10, afterCreate.qtyOnHand)
        assertEquals(0, afterCreate.avgCost.amount.compareTo(Money.of("5").amount))

        val purchase = requireNotNull(repository.getLineDetail(findLineId()))
        assertTrue(purchase.isLatest)
        assertEquals(number, purchase.invoice.number)

        assertTrue(repository.deletePurchase(purchase.line.id))
        val afterDelete = database.itemDao().getById(itemId)!!
        assertEquals(0, afterDelete.qtyOnHand)
    }

    @Test
    fun deletingTheLatestOfTwoPurchases_revertsToPriorAvgCostExactly() = runTest {
        // Item starts at qty=10, avgCost=2 (set up in @Before).
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now())
        val afterFirst = database.itemDao().getById(itemId)!!
        // (2*10 + 4*10) / 20 = 3
        assertEquals(0, afterFirst.avgCost.amount.compareTo(Money.of("3").amount))
        assertEquals(20, afterFirst.qtyOnHand)

        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("10"), date = Instant.now())
        val afterSecond = database.itemDao().getById(itemId)!!
        // (3*20 + 10*10) / 30 = 160/30 = 5.333333
        assertEquals(0, afterSecond.avgCost.amount.compareTo(Money.of("5.333333").amount))
        assertEquals(30, afterSecond.qtyOnHand)

        val latestLineId = findLineId()
        assertTrue(repository.deletePurchase(latestLineId))

        val afterDelete = database.itemDao().getById(itemId)!!
        assertEquals(20, afterDelete.qtyOnHand)
        // Must land back exactly on the avgCost from right after the first purchase (3), not some
        // approximation — this is the whole point of reversedAvgCost inverting the forward formula.
        assertEquals(0, afterDelete.avgCost.amount.compareTo(Money.of("3").amount))
    }

    @Test
    fun deletingAnOlderPurchase_isRejected() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now())
        val firstLineId = findLineId()
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("10"), date = Instant.now())

        val beforeAttempt = database.itemDao().getById(itemId)!!
        assertFalse(repository.deletePurchase(firstLineId))
        // State must be completely untouched by the rejected attempt.
        val afterAttempt = database.itemDao().getById(itemId)!!
        assertEquals(beforeAttempt.qtyOnHand, afterAttempt.qtyOnHand)
        assertEquals(0, beforeAttempt.avgCost.amount.compareTo(afterAttempt.avgCost.amount))
    }

    @Test
    fun updatingTheLatestPurchase_recomputesFromTheRevertedBase() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now())
        // avgCost=3, qty=20 after this (see above test) — now update it in place to qty=20 @ cost=10.
        val lineId = findLineId()
        val newDate = Instant.now()
        assertTrue(repository.updatePurchase(lineId, newQty = 20, newUnitCost = Money.of("10"), newDate = newDate))

        val after = database.itemDao().getById(itemId)!!
        // Reverted base: qty=10, avgCost=2 (the item's original state). Then apply qty=20 @ cost=10:
        // (2*10 + 10*20) / 30 = 220/30 = 7.333333
        assertEquals(30, after.qtyOnHand)
        assertEquals(0, after.avgCost.amount.compareTo(Money.of("7.333333").amount))
    }

    @Test
    fun updatingAnOlderPurchase_isRejected() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now())
        val firstLineId = findLineId()
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("10"), date = Instant.now())

        assertFalse(repository.updatePurchase(firstLineId, newQty = 99, newUnitCost = Money.of("1"), newDate = Instant.now()))
    }

    /** The single most-recently-inserted purchase line (this suite only ever has one item in play). */
    private suspend fun findLineId(): Long = database.purchaseInvoiceDao().latestLineIdForItem(itemId)!!
}
