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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The item avgCost field is overwritten in place with no historical snapshot per purchase, so any
 * purchase — not just the most recent — can be edited/deleted: [PurchasesRepository.recomputeAvgCost]
 * recomputes it from scratch by replaying the item's full purchase/sale history afterward. These
 * tests pin down that replay math, including its documented approximation (the oldest *remaining*
 * purchase's own unit cost stands in for the item's true original avgCost, since that original cost
 * basis isn't separately recorded anywhere once a historical purchase changes).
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
        repository = PurchasesRepository(
            database,
            database.purchaseInvoiceDao(),
            database.documentSequenceDao(),
            database.itemDao(),
            database.salesInvoiceDao(),
        )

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
        // Only the first purchase (qty10@4) remains. Replay starts from openingQty=10 @ that
        // purchase's own cost (4) — the documented stand-in for the item's true original avgCost
        // (2), since that original cost basis is no longer recoverable once a purchase is deleted:
        // (4*10 + 4*10)/20 = 4. Not 3 (the item's actual pre-purchase avgCost) — this is the
        // approximation [PurchasesRepository.recomputeAvgCost] documents.
        assertEquals(0, afterDelete.avgCost.amount.compareTo(Money.of("4").amount))
    }

    @Test
    fun deletingAnOlderPurchase_succeedsAndRecomputesAvgCostFromRemainingPurchase() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now().minusSeconds(10))
        val firstLineId = findLineId()
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("10"), date = Instant.now())
        // afterSecond (see deletingTheLatestOfTwoPurchases... above): avgCost=5.333333, qty=30.

        assertTrue(repository.deletePurchase(firstLineId))

        val after = database.itemDao().getById(itemId)!!
        assertEquals(20, after.qtyOnHand)
        // Only the second purchase (qty10@10) remains. Replay starts from openingQty=10 @ that
        // purchase's own cost (10, the documented stand-in for the item's true original avgCost):
        // (10*10 + 10*10)/20 = 10.
        assertEquals(0, after.avgCost.amount.compareTo(Money.of("10").amount))
    }

    @Test
    fun updatingTheOnlyPurchase_recomputesFromItsOwnNewCost() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now())
        // avgCost=3, qty=20 after this (see above test) — now update it in place to qty=20 @ cost=10.
        val lineId = findLineId()
        val newDate = Instant.now()
        assertTrue(repository.updatePurchase(lineId, newQty = 20, newUnitCost = Money.of("10"), newDate = newDate))

        val after = database.itemDao().getById(itemId)!!
        assertEquals(30, after.qtyOnHand)
        // Only this (now-updated) purchase remains. Replay starts from openingQty=10 @ its own new
        // cost (10, the documented stand-in for the item's true original avgCost): (10*10 + 10*20)/30 = 10.
        assertEquals(0, after.avgCost.amount.compareTo(Money.of("10").amount))
    }

    @Test
    fun updatingAnOlderPurchase_succeedsAndRecomputesAvgCostFromBothPurchases() = runTest {
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("4"), date = Instant.now().minusSeconds(10))
        val firstLineId = findLineId()
        repository.createPurchase(itemId, qty = 10, unitCost = Money.of("10"), date = Instant.now())
        // afterSecond (see deletingTheLatestOfTwoPurchases... above): avgCost=5.333333, qty=30.

        // Update the OLDER purchase's cost in place (qty unchanged), keeping it dated before the second purchase.
        assertTrue(
            repository.updatePurchase(firstLineId, newQty = 10, newUnitCost = Money.of("6"), newDate = Instant.now().minusSeconds(10)),
        )

        val after = database.itemDao().getById(itemId)!!
        assertEquals(30, after.qtyOnHand)
        // Replay from openingQty=10 @ the oldest remaining purchase's own cost (6, the documented
        // stand-in for the item's true original avgCost): (6*10 + 6*10)/20 = 6, then second purchase
        // (qty10@10): (6*20 + 10*10)/30 = 220/30 = 7.333333.
        assertEquals(0, after.avgCost.amount.compareTo(Money.of("7.333333").amount))
    }

    /** The single most-recently-inserted purchase line (this suite only ever has one item in play). */
    private suspend fun findLineId(): Long = database.purchaseInvoiceDao().latestLineIdForItem(itemId)!!
}
