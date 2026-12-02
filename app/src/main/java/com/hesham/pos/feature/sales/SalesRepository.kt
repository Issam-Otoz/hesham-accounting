package com.hesham.pos.feature.sales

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
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.core.notifications.LowStockNotifier
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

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
     * Edits only an invoice's payment split (items/qty stay as sold, same as Purchase/Receipt
     * edit's scope) — designer note: invoice detail needs تعديل same as the other document types.
     * Reverses the old debt's balance effect and reapplies the recomputed one, same pattern as
     * [ReceiptsRepository.updateReceipt][com.hesham.pos.feature.receipts.ReceiptsRepository.updateReceipt].
     */
    suspend fun updateInvoice(
        invoice: SalesInvoiceEntity,
        conversionRate: Money,
        paidUsdCash: Money,
        paidSypCash: Money,
    ): Boolean = database.withTransaction {
        val customer = customerDao.getById(invoice.customerId) ?: return@withTransaction false
        val balanceWithoutOld = BalanceCalculator.afterReceipt(customer.balance, invoice.debtUsd)
        val newDebtUsd = PaymentSplitter.manualEntry(invoice.totalUsd, paidUsdCash, paidSypCash, conversionRate).debtUsd
        val newBalance = BalanceCalculator.afterInvoice(balanceWithoutOld, newDebtUsd)

        salesInvoiceDao.update(
            invoice.copy(
                conversionRate = conversionRate,
                paidUsdCash = paidUsdCash,
                paidSypCash = paidSypCash,
                debtUsd = newDebtUsd,
                balanceAfter = newBalance,
            ),
        )
        customerDao.updateBalance(invoice.customerId, newBalance)
        true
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
