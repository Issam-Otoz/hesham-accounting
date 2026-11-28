package com.hesham.pos.feature.receipts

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

    /** Assigns a number, records the receipt, and applies it to the customer's balance/lastVisit. */
    suspend fun createReceipt(customerId: Long, amountUsd: Money, conversionRate: Money): String =
        database.withTransaction {
            val now = Instant.now()
            val customer = requireNotNull(customerDao.getById(customerId)) { "Customer $customerId not found" }
            val number = documentSequenceDao.nextNumber(DocumentType.RECEIPT, LocalDate.now())
            val newBalance = BalanceCalculator.afterReceipt(customer.balance, amountUsd)

            receiptDao.insert(
                ReceiptEntity(
                    number = number,
                    customerId = customerId,
                    date = now,
                    amountUsd = amountUsd,
                    conversionRate = conversionRate,
                    amountSyp = amountUsd * conversionRate.amount,
                    balanceAfter = newBalance,
                ),
            )
            customerDao.updateBalanceAndLastVisit(customerId, newBalance, now)
            number
        }

    /** Reverses the old balance effect and reapplies the new amount (designer note: receipt detail has تعديل). */
    suspend fun updateReceipt(receipt: ReceiptEntity, amountUsd: Money, conversionRate: Money) {
        database.withTransaction {
            val customer = requireNotNull(customerDao.getById(receipt.customerId)) { "Customer ${receipt.customerId} not found" }
            val balanceWithoutOld = BalanceCalculator.afterInvoice(customer.balance, receipt.amountUsd)
            val newBalance = BalanceCalculator.afterReceipt(balanceWithoutOld, amountUsd)

            receiptDao.update(
                receipt.copy(
                    amountUsd = amountUsd,
                    conversionRate = conversionRate,
                    amountSyp = amountUsd * conversionRate.amount,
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
                val restoredBalance = BalanceCalculator.afterInvoice(customer.balance, receipt.amountUsd)
                customerDao.updateBalance(receipt.customerId, restoredBalance)
            }
            receiptDao.delete(receipt)
        }
    }
}
