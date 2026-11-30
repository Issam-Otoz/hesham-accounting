package com.hesham.pos.feature.reports

import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.PurchaseInvoiceDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class DailyPoint(val date: LocalDate, val value: Money)

data class OverviewMetric(
    val total: Money,
    /** null when there's no previous-period data to compare against (division by zero), shown as "—". */
    val changePercent: Double?,
    val series: List<DailyPoint>,
)

data class OverviewData(
    val sales: OverviewMetric,
    val profit: OverviewMetric,
    val capital: OverviewMetric,
    val debts: OverviewMetric,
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

private fun percentChange(current: Money, previous: Money): Double? {
    if (previous.amount.signum() == 0) return null
    return (current.amount - previous.amount).divide(previous.amount.abs(), java.math.MathContext(6)).toDouble() * 100.0
}

/**
 * Reports Overview dashboard — Figma node `1:1549`'s file text-dump showed nothing beyond date
 * fields, so Phase 7's reading built those fields as a cross-screen default-range setter instead
 * (see [ReportDateRangeDefaults]). The client later sent the actual intended design (a screenshot):
 * four stat cards — total sales, net profit, total capital, total debts — each with a
 * percent-change-vs-previous-period badge, and a daily trend chart per metric.
 *
 * Sales and profit are genuine date-ranged flows, so both their stat-card totals and their charts
 * are strictly bound to the selected range. Capital and debts are point-in-time balances — the
 * existing Inventory/Debt reports already establish the precedent that these are "always current,
 * no filters" (see [ReportsRepository.observeDebtRows]'s doc comment) — so their stat-card numbers
 * stay live/current regardless of the selected range, matching that precedent, while their charts
 * reconstruct a historical trend via [netCapitalDeltaByDay]/[netDebtDeltaByDay] so the client's
 * "curves for these too, by the same date range" request is still satisfied. Profit (and therefore
 * the capital trend's "cost of goods sold" side) reuses the exact same simplification the existing
 * Profit Report already uses: current `item.avgCost`, not a historical per-sale cost snapshot (this
 * app's moving-average costing doesn't keep one) — so this is consistent with, not a new deviation
 * from, what's already shipped.
 */
class OverviewRepository @Inject constructor(
    private val salesInvoiceDao: SalesInvoiceDao,
    private val purchaseInvoiceDao: PurchaseInvoiceDao,
    private val receiptDao: ReceiptDao,
    private val customerDao: CustomerDao,
    private val itemDao: ItemDao,
) {
    suspend fun load(start: LocalDate, end: LocalDate): OverviewData {
        val invoices = salesInvoiceDao.observeAll().first()
        val saleLines = salesInvoiceDao.observeAllLines().first()
        val purchaseInvoices = purchaseInvoiceDao.observeAll().first()
        val purchaseLines = purchaseInvoiceDao.observeAllLines().first()
        val receipts = receiptDao.observeAll().first()
        val customers = customerDao.observeAll().first()
        val items = itemDao.observeAll().first().associateBy { it.id }

        val invoicesById = invoices.associateBy { it.id }
        val purchaseInvoicesById = purchaseInvoices.associateBy { it.id }

        val periodDays = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1
        val prevEnd = start.minusDays(1)
        val prevStart = prevEnd.minusDays(periodDays - 1)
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

        val purchaseCostByDay = purchaseLines.mapNotNull { line ->
            val date = purchaseInvoicesById[line.purchaseId]?.date?.toLocalDate() ?: return@mapNotNull null
            date to line.unitCost * line.qty.toBigDecimal()
        }.groupBy({ it.first }, { it.second }).mapValues { (_, amounts) -> amounts.fold(Money.ZERO) { a, b -> a + b } }

        val salesCogsByDay = saleLines.mapNotNull { line ->
            val date = invoicesById[line.invoiceId]?.date?.toLocalDate() ?: return@mapNotNull null
            date to (items[line.itemId]?.avgCost ?: Money.ZERO) * line.qty.toBigDecimal()
        }.groupBy({ it.first }, { it.second }).mapValues { (_, amounts) -> amounts.fold(Money.ZERO) { a, b -> a + b } }

        val netCapitalDeltaByDay: Map<LocalDate, Money> =
            (purchaseCostByDay.keys + salesCogsByDay.keys).associateWith { d ->
                (purchaseCostByDay[d] ?: Money.ZERO) - (salesCogsByDay[d] ?: Money.ZERO)
            }

        val debtIncurredByDay = invoices.groupBy { it.date.toLocalDate() }
            .mapValues { (_, invs) -> invs.fold(Money.ZERO) { a, i -> a + i.debtUsd } }
        val debtCollectedByDay = receipts.groupBy { it.date.toLocalDate() }
            .mapValues { (_, rs) -> rs.fold(Money.ZERO) { a, r -> a + r.amountUsd } }
        val netDebtDeltaByDay: Map<LocalDate, Money> =
            (debtIncurredByDay.keys + debtCollectedByDay.keys).associateWith { d ->
                (debtIncurredByDay[d] ?: Money.ZERO) - (debtCollectedByDay[d] ?: Money.ZERO)
            }

        val currentCapital = items.values.fold(Money.ZERO) { acc, item -> acc + item.avgCost * item.qtyOnHand.toBigDecimal() }
        val currentDebts = customers.filter { it.balance > Money.ZERO }.fold(Money.ZERO) { acc, c -> acc + c.balance }

        /** Walks backward from [currentTotal] (true as of "today") to a day-by-day series over [from]..[to]. */
        fun reconstructSeries(from: LocalDate, to: LocalDate, currentTotal: Money, deltaByDay: Map<LocalDate, Money>): List<DailyPoint> {
            var running = currentTotal - deltaByDay.sumBetween(to.plusDays(1), today)
            val points = ArrayDeque<DailyPoint>()
            var d = to
            while (!d.isBefore(from)) {
                points.addFirst(DailyPoint(d, running))
                running -= deltaByDay[d] ?: Money.ZERO
                d = d.minusDays(1)
            }
            return points
        }

        fun asOf(date: LocalDate, currentTotal: Money, deltaByDay: Map<LocalDate, Money>): Money =
            currentTotal - deltaByDay.sumBetween(date.plusDays(1), today)

        fun dailySeries(from: LocalDate, to: LocalDate, byDay: Map<LocalDate, Money>): List<DailyPoint> {
            val points = mutableListOf<DailyPoint>()
            var d = from
            while (!d.isAfter(to)) {
                points += DailyPoint(d, byDay[d] ?: Money.ZERO)
                d = d.plusDays(1)
            }
            return points
        }

        val salesTotal = salesByDay.sumBetween(start, end)
        val salesPrevTotal = salesByDay.sumBetween(prevStart, prevEnd)
        val profitTotal = profitByDay.sumBetween(start, end)
        val profitPrevTotal = profitByDay.sumBetween(prevStart, prevEnd)
        val capitalPrev = asOf(prevEnd, currentCapital, netCapitalDeltaByDay)
        val debtsPrev = asOf(prevEnd, currentDebts, netDebtDeltaByDay)

        return OverviewData(
            sales = OverviewMetric(salesTotal, percentChange(salesTotal, salesPrevTotal), dailySeries(start, end, salesByDay)),
            profit = OverviewMetric(profitTotal, percentChange(profitTotal, profitPrevTotal), dailySeries(start, end, profitByDay)),
            capital = OverviewMetric(
                currentCapital,
                percentChange(currentCapital, capitalPrev),
                reconstructSeries(start, end, currentCapital, netCapitalDeltaByDay),
            ),
            debts = OverviewMetric(
                currentDebts,
                percentChange(currentDebts, debtsPrev),
                reconstructSeries(start, end, currentDebts, netDebtDeltaByDay),
            ),
        )
    }
}
