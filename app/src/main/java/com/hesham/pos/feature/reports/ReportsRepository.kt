package com.hesham.pos.feature.reports

import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.CategoryDao
import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.ReportDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.ReportEntity
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.domain.DocumentType
import com.hesham.pos.core.domain.Money
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

class ReportsRepository @Inject constructor(
    private val database: AppDatabase,
    private val reportDao: ReportDao,
    private val documentSequenceDao: DocumentSequenceDao,
    private val customerDao: CustomerDao,
    private val itemDao: ItemDao,
    private val categoryDao: CategoryDao,
    private val salesInvoiceDao: SalesInvoiceDao,
) {
    fun observeByType(type: ReportType): Flow<List<ReportEntity>> = reportDao.observeByType(type)

    suspend fun getById(id: Long): ReportEntity? = reportDao.getById(id)

    fun observeById(id: Long): Flow<ReportEntity?> = reportDao.observeById(id)

    fun decodeFilters(json: String): ReportFilters = Json.decodeFromString(ReportFilters.serializer(), json)

    /** Designer note: each report gets an "RE{YY}-{MM}{NNNN}" number, same sequence family as everything else. */
    suspend fun createReport(type: ReportType, filters: ReportFilters): Long = database.withTransaction {
        val number = documentSequenceDao.nextNumber(DocumentType.REPORT, LocalDate.now())
        reportDao.insert(
            ReportEntity(
                number = number,
                type = type,
                filtersJson = Json.encodeToString(ReportFilters.serializer(), filters),
                createdAt = Instant.now(),
            ),
        )
    }

    suspend fun delete(report: ReportEntity) {
        reportDao.delete(report)
    }

    /** Matching sales-invoice lines for the given filters; Sales and Profit reports both read this. */
    fun observeSalesLineRows(filters: ReportFilters): Flow<List<SalesLineReportRow>> = combine(
        salesInvoiceDao.observeAll(),
        salesInvoiceDao.observeAllLines(),
        customerDao.observeAll(),
        itemDao.observeAll(),
    ) { invoices, lines, customers, items ->
        val invoicesById = invoices.associateBy { it.id }
        val customersById = customers.associateBy { it.id }
        val itemsById = items.associateBy { it.id }
        lines.mapNotNull { line ->
            val invoice = invoicesById[line.invoiceId] ?: return@mapNotNull null
            val customer = customersById[invoice.customerId] ?: return@mapNotNull null
            val item = itemsById[line.itemId] ?: return@mapNotNull null
            if (filters.customerId != null && invoice.customerId != filters.customerId) return@mapNotNull null
            if (filters.itemId != null && line.itemId != filters.itemId) return@mapNotNull null
            if (filters.categoryId != null && item.categoryId != filters.categoryId) return@mapNotNull null
            val dateMillis = invoice.date.toEpochMilli()
            if (filters.startDateEpochMilli != null && dateMillis < filters.startDateEpochMilli) return@mapNotNull null
            // endDateEpochMilli is local midnight of the selected day; the whole day is included by
            // comparing against the start of the *next* day instead of treating it as an exact bound.
            if (filters.endDateEpochMilli != null && dateMillis >= filters.endDateEpochMilli + MILLIS_PER_DAY) return@mapNotNull null
            SalesLineReportRow(
                date = invoice.date,
                invoiceNumber = invoice.number,
                customerName = customer.name,
                itemName = item.name,
                categoryId = item.categoryId,
                qty = line.qty,
                unitPrice = line.unitPriceUsd,
                lineTotal = line.lineTotalUsd,
                avgCost = item.avgCost,
            )
        }.sortedByDescending { it.date }
    }

    /**
     * Matching items; the date range filters by `lastMovementAt` (items with no movement yet are
     * excluded once a range is set) since items themselves have no inherent date — a judgment call,
     * not something the designer notes spell out.
     */
    fun observeInventoryRows(filters: ReportFilters): Flow<List<InventoryReportRow>> = combine(
        itemDao.observeAll(),
        categoryDao.observeAll(),
    ) { items, categories ->
        val categoriesById = categories.associateBy { it.id }
        items.filter { item ->
            (filters.itemId == null || item.id == filters.itemId) &&
                (filters.categoryId == null || item.categoryId == filters.categoryId) &&
                (filters.startDateEpochMilli == null || (item.lastMovementAt != null && item.lastMovementAt.toEpochMilli() >= filters.startDateEpochMilli)) &&
                // See observeSalesLineRows: endDateEpochMilli is local midnight, so the bound is the start of the next day.
                (filters.endDateEpochMilli == null || (item.lastMovementAt != null && item.lastMovementAt.toEpochMilli() < filters.endDateEpochMilli + MILLIS_PER_DAY))
        }.map { item ->
            InventoryReportRow(
                itemCode = item.code,
                itemName = item.name,
                categoryName = categoriesById[item.categoryId]?.name.orEmpty(),
                qtyOnHand = item.qtyOnHand,
                avgCost = item.avgCost,
                totalCost = item.avgCost * item.qtyOnHand.toBigDecimal(),
            )
        }
    }

    /** Designer note: "this report shows all debts as of the current date" — always computed live, no filters. */
    fun observeDebtRows(): Flow<List<DebtReportRow>> = customerDao.observeAll().map { customers ->
        customers
            .filter { it.balance > Money.ZERO }
            .map { DebtReportRow(it.code, it.name, it.balance) }
            .sortedByDescending { it.debt.amount }
    }

    /** One-shot result count shown as the reports-list summary column (the file's "11"/"12" sample values). */
    suspend fun countResults(report: ReportEntity): Int {
        val filters = decodeFilters(report.filtersJson)
        return when (report.type) {
            ReportType.SALES, ReportType.PROFIT -> observeSalesLineRows(filters).first().size
            ReportType.INVENTORY -> observeInventoryRows(filters).first().size
            ReportType.DEBT -> observeDebtRows().first().size
        }
    }
}
