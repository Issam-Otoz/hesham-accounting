package com.hesham.pos.feature.reports

import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.domain.Money
import com.hesham.pos.feature.cashbox.CashBoxRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class DailyPoint(val date: LocalDate, val value: Money)

data class OverviewMetric(val total: Money, val series: List<DailyPoint>)

data class OverviewData(
    val sales: OverviewMetric,
    val profit: OverviewMetric,
    val cashBox: OverviewMetric,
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

/**
 * Reports Overview dashboard. Four stat cards — sales, profit, cash box, debts — each with a daily
 * trend chart strictly bound to the selected date range. Client feedback on the previous version
 * ("what would it even compare against? previous period — which one? just drop the comparison")
 * removed the vs-previous-period % badge entirely; [OverviewMetric] no longer carries one.
 *
 * Sales and profit are genuine date-ranged flows, so both their stat-card totals and their charts
 * are strictly bound to the selected range. Debts is a point-in-time balance; the existing
 * Inventory/Debt reports already establish the precedent that this is "always current, no filters"
 * (see [ReportsRepository.observeDebtRows]'s doc comment), so its stat-card number stays live/current
 * while its chart reconstructs a historical trend via [netDebtDeltaByDay] (current `item.avgCost`
 * applied retroactively — the same simplification the existing Profit Report already uses).
 *
 * Cash box replaces the former "total capital" card (client feedback: "put the cash box instead of
 * [that card]"). Unlike debts, this one is an exact historical reconstruction, not an approximation:
 * [CashBoxRepository] now holds a real ledger (deposits + sales invoices' cash effect), so both the
 * card and its chart are computed precisely as-of each date in the selected range rather than
 * projected backward from a "live now" anchor.
 */
class OverviewRepository @Inject constructor(
    private val salesInvoiceDao: SalesInvoiceDao,
    private val receiptDao: ReceiptDao,
    private val customerDao: CustomerDao,
    private val itemDao: ItemDao,
    private val cashBoxRepository: CashBoxRepository,
) {
    suspend fun load(start: LocalDate, end: LocalDate): OverviewData {
        val invoices = salesInvoiceDao.observeAll().first()
        val saleLines = salesInvoiceDao.observeAllLines().first()
        val receipts = receiptDao.observeAll().first()
        val customers = customerDao.observeAll().first()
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

        val debtIncurredByDay = invoices.groupBy { it.date.toLocalDate() }
            .mapValues { (_, invs) -> invs.fold(Money.ZERO) { a, i -> a + i.debtUsd } }
        val debtCollectedByDay = receipts.groupBy { it.date.toLocalDate() }
            .mapValues { (_, rs) -> rs.fold(Money.ZERO) { a, r -> a + r.amountUsd } }
        val netDebtDeltaByDay: Map<LocalDate, Money> =
            (debtIncurredByDay.keys + debtCollectedByDay.keys).associateWith { d ->
                (debtIncurredByDay[d] ?: Money.ZERO) - (debtCollectedByDay[d] ?: Money.ZERO)
            }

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

        return OverviewData(
            sales = OverviewMetric(salesByDay.sumBetween(start, end), dailySeries(start, end, salesByDay)),
            profit = OverviewMetric(profitByDay.sumBetween(start, end), dailySeries(start, end, profitByDay)),
            cashBox = OverviewMetric(CashBoxRepository.balanceAsOf(cashBoxRows, end), cashBoxSeries(start, end)),
            debts = OverviewMetric(currentDebts, reconstructSeries(start, end, currentDebts, netDebtDeltaByDay)),
        )
    }
}
