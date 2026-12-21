package com.hesham.pos.feature.sales

import com.hesham.pos.core.domain.PaymentCurrency
import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.domain.BalanceCalculator
import com.hesham.pos.core.domain.DocumentType
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.notifications.LowStockNotifier
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SalesRepository @Inject constructor(
    private val database: AppDatabase,
    private val salesInvoiceDao: SalesInvoiceDao,
    private val documentSequenceDao: DocumentSequenceDao,
    private val customerDao: CustomerDao,
    private val itemDao: ItemDao,
    private val lowStockNotifier: LowStockNotifier,
) {
    fun observeAll(): Flow<List<SalesInvoiceEntity>> = salesInvoiceDao.observeAll()

    fun search(query: String): Flow<List<SalesInvoiceEntity>> = salesInvoiceDao.search(query)

    suspend fun getById(id: Long): SalesInvoiceEntity? = salesInvoiceDao.getById(id)

    fun observeById(id: Long): Flow<SalesInvoiceEntity?> = salesInvoiceDao.observeById(id)

    suspend fun getByNumber(number: String): SalesInvoiceEntity? = salesInvoiceDao.getByNumber(number)

    suspend fun linesForInvoice(invoiceId: Long): List<SalesInvoiceLineEntity> = salesInvoiceDao.linesForInvoice(invoiceId)

    /** Client: default a new invoice's price to the last price actually charged to this customer
     * for an item, not the price-tier default. Keeps only the newest row per itemId. */
    fun observeLastPrices(customerId: Long): Flow<Map<Long, Money>> =
        salesInvoiceDao.observeLastPricesForCustomer(customerId).map { rows ->
            val result = LinkedHashMap<Long, Money>()
            rows.forEach { result.putIfAbsent(it.itemId, it.unitPriceUsd) }
            result
        }

    /**
     * The one-transaction composition Phase 1 deliberately deferred: assign number, write the
     * invoice + lines, decrement stock, update the customer's balance and last-visit, then
     * notify for any line that crossed its low-stock threshold. Returns the new invoice number.
     */
    suspend fun createInvoice(
        customerId: Long,
        lines: List<CartLine>,
        conversionRate: Money,
        paidUsdCash: Money,
        paidSypCash: Money,
        debtUsd: Money,
        discountUsd: Money = Money.ZERO,
        currency: PaymentCurrency = PaymentCurrency.USD,
    ): String {
        val (number, lowStockItems) = database.withTransaction {
            val now = Instant.now()
            val customer = requireNotNull(customerDao.getById(customerId)) { "Customer $customerId not found" }
            val number = documentSequenceDao.nextNumber(DocumentType.SALES_INVOICE, LocalDate.now())
            val totalUsd = lines.fold(Money.ZERO) { acc, line -> acc + line.lineTotal }
            val newBalance = BalanceCalculator.afterInvoice(customer.balance, debtUsd)

            salesInvoiceDao.insertWithLines(
                invoice = SalesInvoiceEntity(
                    number = number,
                    customerId = customerId,
                    date = now,
                    conversionRate = conversionRate,
                    totalUsd = totalUsd,
                    paidUsdCash = paidUsdCash,
                    paidSypCash = paidSypCash,
                    debtUsd = debtUsd,
                    balanceAfter = newBalance,
                    discountUsd = discountUsd,
                    currency = currency,
                ),
                lines = lines.map { line ->
                    SalesInvoiceLineEntity(
                        invoiceId = 0,
                        itemId = line.item.id,
                        qty = line.qty,
                        unitPriceUsd = line.unitPrice,
                        lineTotalUsd = line.lineTotal,
                    )
                },
            )

            customerDao.updateBalanceAndLastVisit(customerId, newBalance, now)

            val lowStockItems: List<ItemEntity> = lines.mapNotNull { line ->
                itemDao.adjustQty(line.item.id, -line.qty, now.toEpochMilli())
                val remainingQty = line.item.qtyOnHand - line.qty
                if (remainingQty <= line.item.lowStockThreshold) line.item.copy(qtyOnHand = remainingQty) else null
            }

            number to lowStockItems
        }

        lowStockItems.forEach { lowStockNotifier.notifyLowStock(it) }
        return number
    }

    /**
     * Full edit — client: "تعديل فاتورة المبيعات عم يرجعني لعدل بس على الدفع... المفترض يرجعني
     * لصفحة الفاتورة" (editing only let me edit payment; it should let me edit the invoice's
     * items). Replaces the invoice's lines (not just its payment split) by reversing the old
     * lines' stock + balance effects first, then reapplying the new ones — the same two halves
     * [createInvoice] and [deleteInvoice] each do separately, composed here as one transaction.
     */
    suspend fun updateInvoiceWithLines(
        invoiceId: Long,
        lines: List<CartLine>,
        conversionRate: Money,
        paidUsdCash: Money,
        paidSypCash: Money,
        debtUsd: Money,
        discountUsd: Money = Money.ZERO,
        currency: PaymentCurrency = PaymentCurrency.USD,
    ): Boolean {
        val lowStockItems = database.withTransaction {
            val invoice = salesInvoiceDao.getById(invoiceId) ?: return@withTransaction null
            val customer = customerDao.getById(invoice.customerId) ?: return@withTransaction null
            val now = Instant.now()

            val oldLines = salesInvoiceDao.linesForInvoice(invoiceId)
            oldLines.forEach { line -> itemDao.adjustQty(line.itemId, line.qty, now.toEpochMilli()) }
            salesInvoiceDao.deleteLinesForInvoice(invoiceId)
            salesInvoiceDao.insertLines(
                lines.map { line ->
                    SalesInvoiceLineEntity(
                        invoiceId = invoiceId,
                        itemId = line.item.id,
                        qty = line.qty,
                        unitPriceUsd = line.unitPrice,
                        lineTotalUsd = line.lineTotal,
                    )
                },
            )

            val balanceWithoutOld = BalanceCalculator.afterReceipt(customer.balance, invoice.debtUsd)
            val totalUsd = lines.fold(Money.ZERO) { acc, line -> acc + line.lineTotal }
            val newBalance = BalanceCalculator.afterInvoice(balanceWithoutOld, debtUsd)

            salesInvoiceDao.update(
                invoice.copy(
                    conversionRate = conversionRate,
                    totalUsd = totalUsd,
                    paidUsdCash = paidUsdCash,
                    paidSypCash = paidSypCash,
                    debtUsd = debtUsd,
                    balanceAfter = newBalance,
                    discountUsd = discountUsd,
                    currency = currency,
                ),
            )
            customerDao.updateBalance(invoice.customerId, newBalance)

            lines.mapNotNull { line ->
                itemDao.adjustQty(line.item.id, -line.qty, now.toEpochMilli())
                val remainingQty = line.item.qtyOnHand - line.qty
                if (remainingQty <= line.item.lowStockThreshold) line.item.copy(qtyOnHand = remainingQty) else null
            }
        } ?: return false

        lowStockItems.forEach { lowStockNotifier.notifyLowStock(it) }
        return true
    }

    /** Reverses the stock and balance effects of [createInvoice] before deleting the invoice. */
    suspend fun deleteInvoice(invoice: SalesInvoiceEntity) {
        database.withTransaction {
            val now = Instant.now().toEpochMilli()
            val lines = salesInvoiceDao.linesForInvoice(invoice.id)
            lines.forEach { line -> itemDao.adjustQty(line.itemId, line.qty, now) }

            customerDao.getById(invoice.customerId)?.let { customer ->
                val restoredBalance = BalanceCalculator.afterReceipt(customer.balance, invoice.debtUsd)
                customerDao.updateBalance(invoice.customerId, restoredBalance)
            }

            salesInvoiceDao.delete(invoice)
        }
    }
}
