package com.hesham.pos.feature.reports

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.PurchaseInvoiceEntity
import com.hesham.pos.core.database.entities.PurchaseLineEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins down [OverviewRepository]'s capital/debt reconstruction math (anchored-backward-walk from
 * the live current value) and the sales/profit/percent-change arithmetic, using a hand-verified
 * timeline. See the repository's own doc comment for why capital/debt history is an approximation
 * (current avgCost applied retroactively, same simplification the Profit Report already uses) while
 * the "current" snapshot numbers are always exact.
 */
@RunWith(AndroidJUnit4::class)
class OverviewRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: OverviewRepository
    private var itemId: Long = 0
    private var customerId: Long = 0
    private val today: LocalDate = LocalDate.now()

    private fun instantAt(daysAgo: Long): Instant =
        today.minusDays(daysAgo).atStartOfDay(ZoneId.systemDefault()).toInstant()

    @Before
    fun setUp() = runTest {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OverviewRepository(
            database.salesInvoiceDao(),
            database.purchaseInvoiceDao(),
            database.receiptDao(),
            database.customerDao(),
            database.itemDao(),
        )

        val categoryId = database.categoryDao().insert(CategoryEntity(name = "Test", imagePath = null))
        itemId = database.itemDao().insert(
            ItemEntity(
                code = "0W0001", partNumber = null, name = "Widget", categoryId = categoryId,
                avgCost = Money.ZERO, price1 = Money.of("10"), price2 = Money.of("10"), price3 = Money.of("10"),
                qtyOnHand = 0, lowStockThreshold = 0, openingQty = 0, imagePath = null, lastMovementAt = null,
            ),
        )
        customerId = database.customerDao().insert(
            CustomerEntity(
                code = "0C0001", name = "Ahmad", phoneCountryCode = null, phone = null, address = null,
                priceLevel = 1, balance = Money.ZERO, lastVisit = null, createdAt = Instant.now(),
            ),
        )

        // Timeline (today-5 .. today), all costed at avgCost=4 throughout so "current avgCost
        // applied retroactively" and "true historical avgCost" coincide — keeps expected numbers
        // hand-verifiable without the test itself needing to re-derive the simplification.
        purchase(daysAgo = 5, qty = 10, unitCost = "4") // qty10 avgCost4 capital40
        sale(daysAgo = 4, qty = 2, price = "9", debt = "18") // cogs8 profit10 qty8 capital32 debts18
        receipt(daysAgo = 3, amount = "10") // debts8 (prevEnd)
        purchase(daysAgo = 2, qty = 12, unitCost = "4") // qty20 avgCost4 capital80 (start)
        sale(daysAgo = 1, qty = 5, price = "10", debt = "50") // cogs20 profit30 qty15 capital60 debts58
        receipt(daysAgo = 0, amount = "20") // debts38 (end/today)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun purchase(daysAgo: Long, qty: Int, unitCost: String) {
        val item = database.itemDao().getById(itemId)!!
        val cost = Money.of(unitCost)
        val lineTotal = cost * qty.toBigDecimal()
        val newQty = item.qtyOnHand + qty
        val newAvgCost = (item.avgCost * item.qtyOnHand.toBigDecimal() + lineTotal) / Money(java.math.BigDecimal(newQty))
        val invoiceId = database.purchaseInvoiceDao().insertInvoice(
            PurchaseInvoiceEntity(number = "P$daysAgo", date = instantAt(daysAgo), totalCost = lineTotal),
        )
        database.purchaseInvoiceDao().insertLines(listOf(PurchaseLineEntity(purchaseId = invoiceId, itemId = itemId, qty = qty, unitCost = cost)))
        database.itemDao().update(item.copy(qtyOnHand = newQty, avgCost = newAvgCost))
    }

    private suspend fun sale(daysAgo: Long, qty: Int, price: String, debt: String) {
        val item = database.itemDao().getById(itemId)!!
        val unitPrice = Money.of(price)
        val lineTotal = unitPrice * qty.toBigDecimal()
        val invoiceId = database.salesInvoiceDao().insertInvoice(
            SalesInvoiceEntity(
                number = "S$daysAgo", customerId = customerId, date = instantAt(daysAgo),
                conversionRate = Money.ZERO, totalUsd = lineTotal, paidUsdCash = Money.ZERO,
                paidSypCash = Money.ZERO, debtUsd = Money.of(debt), balanceAfter = Money.ZERO,
            ),
        )
        database.salesInvoiceDao().insertLines(
            listOf(SalesInvoiceLineEntity(invoiceId = invoiceId, itemId = itemId, qty = qty, unitPriceUsd = unitPrice, lineTotalUsd = lineTotal)),
        )
        database.itemDao().update(item.copy(qtyOnHand = item.qtyOnHand - qty))
        val customer = database.customerDao().getById(customerId)!!
        database.customerDao().updateBalance(customerId, customer.balance + Money.of(debt))
    }

    private suspend fun receipt(daysAgo: Long, amount: String) {
        database.receiptDao().insert(
            ReceiptEntity(
                number = "R$daysAgo", customerId = customerId, date = instantAt(daysAgo),
                amountUsd = Money.of(amount), conversionRate = Money.ZERO, amountSyp = Money.ZERO, balanceAfter = Money.ZERO,
            ),
        )
        val customer = database.customerDao().getById(customerId)!!
        database.customerDao().updateBalance(customerId, customer.balance - Money.of(amount))
    }

    private fun assertSeriesEquals(expected: List<String>, actual: List<DailyPoint>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEachIndexed { index, (exp, act) ->
            assertEquals("series[$index]", 0, act.value.amount.compareTo(Money.of(exp).amount))
        }
    }

    @Test
    fun salesAndProfitTotalsAndSeriesMatchOnlyTheCurrentPeriod() = runTest {
        val data = repository.load(today.minusDays(2), today)

        assertEquals(0, data.sales.total.amount.compareTo(Money.of("50").amount))
        assertSeriesEquals(listOf("0", "50", "0"), data.sales.series)

        assertEquals(0, data.profit.total.amount.compareTo(Money.of("30").amount))
        assertSeriesEquals(listOf("0", "30", "0"), data.profit.series)
    }

    @Test
    fun salesAndProfitPercentChangeComparesAgainstThePreviousEqualLengthPeriod() = runTest {
        val data = repository.load(today.minusDays(2), today)

        // previous period (today-5..today-3) sales=18, profit=10
        assertEquals(177.78, data.sales.changePercent!!, 0.01)
        assertEquals(200.0, data.profit.changePercent!!, 0.01)
    }

    @Test
    fun capitalIsLiveNowButReconstructsAnApproximateHistoricalSeries() = runTest {
        val data = repository.load(today.minusDays(2), today)

        // Current capital = qtyOnHand(15) * avgCost(4) = 60, read straight from the item row.
        assertEquals(0, data.capital.total.amount.compareTo(Money.of("60").amount))
        assertSeriesEquals(listOf("80", "60", "60"), data.capital.series)
        // vs capital as-of the previous period's end (32): (60-32)/32 * 100 = 87.5%
        assertEquals(87.5, data.capital.changePercent!!, 0.01)
    }

    @Test
    fun debtsIsLiveNowButReconstructsAnApproximateHistoricalSeries() = runTest {
        val data = repository.load(today.minusDays(2), today)

        // Current debts = sum of positive customer balances = 38.
        assertEquals(0, data.debts.total.amount.compareTo(Money.of("38").amount))
        assertSeriesEquals(listOf("8", "58", "38"), data.debts.series)
        // vs debts as-of the previous period's end (8): (38-8)/8 * 100 = 375%
        assertEquals(375.0, data.debts.changePercent!!, 0.01)
    }

    @Test
    fun changePercentIsNullWhenThereIsNoPreviousPeriodDataAtAll() = runTest {
        // A range entirely before any data exists has nothing to compare itself against either.
        val data = repository.load(today.minusDays(60), today.minusDays(50))
        assertNull(data.sales.changePercent)
        assertNull(data.profit.changePercent)
    }
}
