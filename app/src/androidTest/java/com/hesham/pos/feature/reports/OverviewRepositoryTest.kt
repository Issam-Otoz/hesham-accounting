package com.hesham.pos.feature.reports

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.PurchaseInvoiceEntity
import com.hesham.pos.core.database.entities.PurchaseLineEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.feature.cashbox.CashBoxRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins down [OverviewRepository]'s capital reconstruction math (anchored-backward-walk of each
 * item's qtyOnHand from the live current value) and the sales/profit/cash-box arithmetic, using a
 * hand-verified timeline. See the repository's own doc comment for why capital history is an
 * approximation (current avgCost applied retroactively) while cash box is an exact reconstruction
 * (it has a real ledger) and the "current" snapshot numbers are always exact.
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
        val cashBoxRepository = CashBoxRepository(
            database,
            database.depositDao(),
            database.salesInvoiceDao(),
            database.receiptDao(),
            database.documentSequenceDao(),
        )
        repository = OverviewRepository(
            database.salesInvoiceDao(),
            database.itemDao(),
            database.purchaseInvoiceDao(),
            cashBoxRepository,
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
        // cash +5 -> cash box running 5
        sale(daysAgo = 4, qty = 2, price = "9", debt = "18", paidUsdCash = "5") // cogs8 profit10 qty8 debts18
        receipt(daysAgo = 3, amount = "10") // debts8 (prevEnd); cash box running 5+10=15 (receipts are cash in)
        deposit(daysAgo = 3, amount = "20") // a "دفعة" is money OUT of the cash box; cash box running 15-20=-5
        purchase(daysAgo = 2, qty = 12, unitCost = "4") // qty20 avgCost4 (start)
        // cash 10 USD + 100/10 SYP->USD = 20 -> cash box running -5+20=15
        sale(daysAgo = 1, qty = 5, price = "10", debt = "50", paidUsdCash = "10", paidSypCash = "100", conversionRate = "10") // cogs20 profit30 qty15 debts58
        receipt(daysAgo = 0, amount = "20") // debts38 (end/today); cash box running 15+20=35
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

    private suspend fun sale(
        daysAgo: Long,
        qty: Int,
        price: String,
        debt: String,
        paidUsdCash: String = "0",
        paidSypCash: String = "0",
        conversionRate: String = "0",
    ) {
        val item = database.itemDao().getById(itemId)!!
        val unitPrice = Money.of(price)
        val lineTotal = unitPrice * qty.toBigDecimal()
        val invoiceId = database.salesInvoiceDao().insertInvoice(
            SalesInvoiceEntity(
                number = "S$daysAgo", customerId = customerId, date = instantAt(daysAgo),
                conversionRate = Money.of(conversionRate), totalUsd = lineTotal, paidUsdCash = Money.of(paidUsdCash),
                paidSypCash = Money.of(paidSypCash), debtUsd = Money.of(debt), balanceAfter = Money.ZERO,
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

    private suspend fun deposit(daysAgo: Long, amount: String) {
        database.depositDao().insert(
            DepositEntity(number = "DEP$daysAgo", date = instantAt(daysAgo), amount = Money.of(amount), referenceNumber = null),
        )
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
    fun capitalIsLiveNowButReconstructsAnApproximateHistoricalSeries() = runTest {
        val data = repository.load(today.minusDays(2), today)

        // Current capital = qtyOnHand(15) x avgCost(4) = 60.
        assertEquals(0, data.capital.total.amount.compareTo(Money.of("60").amount))
        // today-2 (after the day-2 purchase, qty 20): 80. today-1 (after the day-1 sale, qty 15): 60. today: 60 (unchanged).
        assertSeriesEquals(listOf("80", "60", "60"), data.capital.series)
    }

    @Test
    fun cashBoxReflectsDepositsSalesInvoiceCashAndReceiptsButNotDebt() = runTest {
        val data = repository.load(today.minusDays(2), today)

        // today-4: sale cash +5. today-3: receipt +10, deposit -20 (a "دفعة" is money OUT of the cash
        // box, not in) -> running -5 (as of the query's start, today-2).
        // today-1: sale cash 10 USD + (100 SYP / rate 10 = 10 USD) = +20 -> running 15.
        // today: receipt +20 -> running 35.
        assertEquals(0, data.cashBox.total.amount.compareTo(Money.of("35").amount))
        assertSeriesEquals(listOf("-5", "15", "35"), data.cashBox.series)
    }
}
