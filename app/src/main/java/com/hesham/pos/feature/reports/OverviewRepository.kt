package com.hesham.pos.feature.reports

import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.domain.Money
import com.hesham.pos.feature.cashbox.CashBoxRepository
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class DailyPoint(val date: LocalDate, val value: Money)

/**
 * Client: "اذا اخترت التاريخ بمدة ثلاث سنوات وتاريخ مدة سنة بيطالع نفس الشي" — a daily point per day
 * over a long range drowns in flat zero days with one spike, so a 1-year and a 3-year selection
 * rendered visually identical. The chart now buckets by week/month for longer ranges so the trend
 * actually "expands/contracts" with the selected span; see [bucketGranularityFor].
 */
enum class ChartGranularity { DAILY, WEEKLY, MONTHLY }

data class OverviewMetric(val total: Money, val series: List<DailyPoint>, val granularity: ChartGranularity = ChartGranularity.DAILY)

fun bucketGranularityFor(start: LocalDate, end: LocalDate): ChartGranularity {
    val days = ChronoUnit.DAYS.between(start, end) + 1
    return when {
        days <= 62 -> ChartGranularity.DAILY
        days <= 366 -> ChartGranularity.WEEKLY
        else -> ChartGranularity.MONTHLY
    }
}

private fun bucketKey(date: LocalDate, granularity: ChartGranularity): LocalDate = when (granularity) {
    ChartGranularity.DAILY -> date
    ChartGranularity.WEEKLY -> date.with(DayOfWeek.MONDAY)
    ChartGranularity.MONTHLY -> date.withDayOfMonth(1)
}

/** For additive flows (sales, profit): sums the daily values that fall in each bucket. */
private fun List<DailyPoint>.bucketedBySum(granularity: ChartGranularity): List<DailyPoint> {
    if (granularity == ChartGranularity.DAILY) return this
    return groupBy { bucketKey(it.date, granularity) }
        .toSortedMap()
        .map { (bucketStart, points) -> DailyPoint(bucketStart, points.fold(Money.ZERO) { acc, p -> acc + p.value }) }
}

/** For point-in-time levels (cash box, capital): takes the last day's value in each bucket. */
private fun List<DailyPoint>.bucketedByLast(granularity: ChartGranularity): List<DailyPoint> {
    if (granularity == ChartGranularity.DAILY) return this
    return groupBy { bucketKey(it.date, granularity) }
        .toSortedMap()
        .map { (bucketStart, points) -> DailyPoint(bucketStart, points.last().value) }
}

data class OverviewData(
    val sales: OverviewMetric,
    val profit: OverviewMetric,
    val cashBox: OverviewMetric,
    val capital: OverviewMetric,
)

private fun Instant.toLocalDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()

private fun Map<LocalDate, Money>.sumBetween(from: LocalDate, to: LocalDate): Money {
    if (from.isAfter(to)) return Money.ZERO
    var total = Money.ZERO
    var d = from
    while (!d.isAfter(to)) {
        total += this[d] ?: Money.ZERO
        d = d.plusDays(1)
    }
    return total
}

/**
 * Reports Overview dashboard. Four stat cards — sales, profit, cash box, capital — each with a daily
 * trend chart strictly bound to the selected date range. Client feedback on the previous version
 * ("what would it even compare against? previous period — which one? just drop the comparison")
 * removed the vs-previous-period % badge entirely; [OverviewMetric] no longer carries one.
 *
 * Sales and profit are genuine date-ranged flows, so both their stat-card totals and their charts
 * are strictly bound to the selected range.
 *
 * Cash box replaces the former "total capital" card (client feedback: "put the cash box instead of
 * [that card]"). Unlike capital, this one is an exact historical reconstruction, not an approximation:
 * [CashBoxRepository] now holds a real ledger (deposits + sales invoices' cash effect), so both the
 * card and its chart are computed precisely as-of each date in the selected range rather than
 * projected backward from a "live now" anchor.
 *
 * Capital replaced a former "total debts" card (client: "بدل اجمالي الديون... يكون رأس المال يعني
 * اديش عندي بضاعة انا كم قيمتها" — instead of total debts, show capital: how much inventory I have
 * and what it's worth). It's a point-in-time inventory valuation (Σ qtyOnHand × avgCost across all
 * items) — the existing Inventory/Debt reports already establish the precedent that this kind of
 * stock-derived figure is "always current, no filters" (see [ReportsRepository.observeDebtRows]'s
 * doc comment), so its stat-card number stays live/current while its chart reconstructs a historical
 * trend by walking each item's qtyOnHand backward day-by-day via sales (stock out) and purchases
 * (stock in), valued at today's `item.avgCost` applied retroactively — the same simplification the
 * existing Profit Report already uses for cost.
 */
class OverviewRepository @Inject constructor(
    private val salesInvoiceDao: SalesInvoiceDao,
    private val itemDao: ItemDao,
    private val purchaseInvoiceDao: PurchaseInvoiceDao,
    private val cashBoxRepository: CashBoxRepository,
) {
    suspend fun load(start: LocalDate, end: LocalDate): OverviewData {
        val invoices = salesInvoiceDao.observeAll().first()
        val saleLines = salesInvoiceDao.observeAllLines().first()
        val purchases = purchaseInvoiceDao.observeAll().first()
        val purchaseLines = purchaseInvoiceDao.observeAllLines().first()
        val items = itemDao.observeAll().first().associateBy { it.id }

        val invoicesById = invoices.associateBy { it.id }
        val today = LocalDate.now()

        val salesByDay = invoices.groupBy { it.date.toLocalDate() }
            .mapValues { (_, invs) -> invs.fold(Money.ZERO) { acc, i -> acc + i.totalUsd } }

        fun profitOfLine(itemId: Long, unitPrice: Money, qty: Int): Money {
            val cost = items[itemId]?.avgCost ?: Money.ZERO
            return (unitPrice - cost) * qty.toBigDecimal()
        }
        val profitByDay = saleLines.mapNotNull { line ->
            val date = invoicesById[line.invoiceId]?.date?.toLocalDate() ?: return@mapNotNull null
            date to profitOfLine(line.itemId, line.unitPriceUsd, line.qty)
        }.groupBy({ it.first }, { it.second }).mapValues { (_, amounts) -> amounts.fold(Money.ZERO) { a, b -> a + b } }

        val purchasesById = purchases.associateBy { it.id }

        /** Net qty change per item caused by that day's purchases (stock in) minus sales (stock out). */
        val purchaseQtyByDay: Map<LocalDate, Map<Long, Int>> = purchaseLines.mapNotNull { line ->
            val date = purchasesById[line.purchaseId]?.date?.toLocalDate() ?: return@mapNotNull null
            date to (line.itemId to line.qty)
        }.groupBy({ it.first }, { it.second }).mapValues { (_, qtyByItem) ->
            qtyByItem.groupBy({ it.first }, { it.second }).mapValues { (_, qtys) -> qtys.sum() }
        }
        val saleQtyByDay: Map<LocalDate, Map<Long, Int>> = saleLines.mapNotNull { line ->
            val date = invoicesById[line.invoiceId]?.date?.toLocalDate() ?: return@mapNotNull null
            date to (line.itemId to line.qty)
        }.groupBy({ it.first }, { it.second }).mapValues { (_, qtyByItem) ->
            qtyByItem.groupBy({ it.first }, { it.second }).mapValues { (_, qtys) -> qtys.sum() }
        }
        val netQtyDeltaByDay: Map<LocalDate, Map<Long, Int>> =
            (purchaseQtyByDay.keys + saleQtyByDay.keys).associateWith { d ->
                val itemIds = purchaseQtyByDay[d]?.keys.orEmpty() + saleQtyByDay[d]?.keys.orEmpty()
                itemIds.associateWith { itemId -> (purchaseQtyByDay[d]?.get(itemId) ?: 0) - (saleQtyByDay[d]?.get(itemId) ?: 0) }
            }

        val currentCapital = items.values.fold(Money.ZERO) { acc, item -> acc + item.avgCost * item.qtyOnHand.toBigDecimal() }

        /** Walks each item's qtyOnHand backward from today to a day-by-day inventory-value series over [from]..[to]. */
        fun capitalSeries(from: LocalDate, to: LocalDate): List<DailyPoint> {
            val qtyAsOf = items.values.associateTo(mutableMapOf()) { it.id to it.qtyOnHand }
            var d = today
            while (d.isAfter(to)) {
                netQtyDeltaByDay[d]?.forEach { (itemId, delta) -> qtyAsOf[itemId] = (qtyAsOf[itemId] ?: 0) - delta }
                d = d.minusDays(1)
            }
            val points = ArrayDeque<DailyPoint>()
            while (!d.isBefore(from)) {
                val value = qtyAsOf.entries.fold(Money.ZERO) { acc, (itemId, qty) ->
                    acc + (items[itemId]?.avgCost ?: Money.ZERO) * qty.toBigDecimal()
                }
                points.addFirst(DailyPoint(d, value))
                netQtyDeltaByDay[d]?.forEach { (itemId, delta) -> qtyAsOf[itemId] = (qtyAsOf[itemId] ?: 0) - delta }
                d = d.minusDays(1)
            }
            return points
        }

        fun dailySeries(from: LocalDate, to: LocalDate, byDay: Map<LocalDate, Money>): List<DailyPoint> {
            val points = mutableListOf<DailyPoint>()
            var d = from
            while (!d.isAfter(to)) {
                points += DailyPoint(d, byDay[d] ?: Money.ZERO)
                d = d.plusDays(1)
            }
            return points
        }

        val cashBoxRows = cashBoxRepository.movementsSnapshot()
        fun cashBoxSeries(from: LocalDate, to: LocalDate): List<DailyPoint> {
            val points = mutableListOf<DailyPoint>()
            var d = from
            while (!d.isAfter(to)) {
                points += DailyPoint(d, CashBoxRepository.balanceAsOf(cashBoxRows, d))
                d = d.plusDays(1)
            }
            return points
        }

        val granularity = bucketGranularityFor(start, end)
        return OverviewData(
            sales = OverviewMetric(salesByDay.sumBetween(start, end), dailySeries(start, end, salesByDay).bucketedBySum(granularity), granularity),
            profit = OverviewMetric(profitByDay.sumBetween(start, end), dailySeries(start, end, profitByDay).bucketedBySum(granularity), granularity),
            cashBox = OverviewMetric(CashBoxRepository.balanceAsOf(cashBoxRows, end), cashBoxSeries(start, end).bucketedByLast(granularity), granularity),
            capital = OverviewMetric(currentCapital, capitalSeries(start, end).bucketedByLast(granularity), granularity),
        )
    }
}
