package com.hesham.pos.feature.receipts

import com.hesham.pos.core.domain.PaymentCurrency
import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.domain.BalanceCalculator
import com.hesham.pos.core.domain.DocumentType
import com.hesham.pos.core.domain.Money
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ReceiptsRepository @Inject constructor(
    private val database: AppDatabase,
    private val receiptDao: ReceiptDao,
    private val documentSequenceDao: DocumentSequenceDao,
    private val customerDao: CustomerDao,
) {
    fun observeAll(): Flow<List<ReceiptEntity>> = receiptDao.observeAll()

    fun search(query: String): Flow<List<ReceiptEntity>> =
        if (query.isBlank()) receiptDao.observeAll() else receiptDao.search(query)

    suspend fun getById(id: Long): ReceiptEntity? = receiptDao.getById(id)

    suspend fun getByNumber(number: String): ReceiptEntity? = receiptDao.getByNumber(number)

    fun observeById(id: Long): Flow<ReceiptEntity?> = receiptDao.observeById(id)

    /**
     * Assigns a number, records the receipt, and applies it to the customer's balance/lastVisit.
     * [amountUsd] and [amountSyp] are independent, additive cash amounts (client feedback: the
     * customer may pay part in USD cash and part in SYP cash at once, not just one or the other) —
     * [conversionRate] only converts the SYP portion into its USD-equivalent for the total credited.
     */
    suspend fun createReceipt(
        customerId: Long,
        amountUsd: Money,
        conversionRate: Money,
        amountSyp: Money = Money.ZERO,
        currency: PaymentCurrency = PaymentCurrency.USD,
    ): String =
        database.withTransaction {
            val now = Instant.now()
            val customer = requireNotNull(customerDao.getById(customerId)) { "Customer $customerId not found" }
            val number = documentSequenceDao.nextNumber(DocumentType.RECEIPT, LocalDate.now())
            val totalUsd = totalOf(amountUsd, amountSyp, conversionRate)
            val newBalance = BalanceCalculator.afterReceipt(customer.balance, totalUsd)

            receiptDao.insert(
                ReceiptEntity(
                    number = number,
                    customerId = customerId,
                    date = now,
                    amountUsd = amountUsd,
                    conversionRate = conversionRate,
                    amountSyp = amountSyp,
                    balanceAfter = newBalance,
                    currency = currency,
                ),
            )
            customerDao.updateBalanceAndLastVisit(customerId, newBalance, now)
            number
        }

    /** Reverses the old balance effect and reapplies the new amount (designer note: receipt detail has تعديل). */
    suspend fun updateReceipt(receipt: ReceiptEntity, amountUsd: Money, conversionRate: Money, amountSyp: Money = Money.ZERO) {
        database.withTransaction {
            val customer = requireNotNull(customerDao.getById(receipt.customerId)) { "Customer ${receipt.customerId} not found" }
            val oldTotalUsd = totalOf(receipt.amountUsd, receipt.amountSyp, receipt.conversionRate)
            val balanceWithoutOld = BalanceCalculator.afterInvoice(customer.balance, oldTotalUsd)
            val newTotalUsd = totalOf(amountUsd, amountSyp, conversionRate)
            val newBalance = BalanceCalculator.afterReceipt(balanceWithoutOld, newTotalUsd)

            receiptDao.update(
                receipt.copy(
                    amountUsd = amountUsd,
                    conversionRate = conversionRate,
                    amountSyp = amountSyp,
                    balanceAfter = newBalance,
                ),
            )
            customerDao.updateBalance(receipt.customerId, newBalance)
        }
    }

    /** Reverses the balance effect of [createReceipt] before deleting the receipt. */
    suspend fun deleteReceipt(receipt: ReceiptEntity) {
        database.withTransaction {
            customerDao.getById(receipt.customerId)?.let { customer ->
                val totalUsd = totalOf(receipt.amountUsd, receipt.amountSyp, receipt.conversionRate)
                val restoredBalance = BalanceCalculator.afterInvoice(customer.balance, totalUsd)
                customerDao.updateBalance(receipt.customerId, restoredBalance)
            }
            receiptDao.delete(receipt)
        }
    }

    /** USD cash plus the SYP cash converted at [conversionRate] (guarded against a zero rate). */
    private fun totalOf(amountUsd: Money, amountSyp: Money, conversionRate: Money): Money =
        amountUsd + if (amountSyp > Money.ZERO && conversionRate > Money.ZERO) amountSyp / conversionRate else Money.ZERO
}
