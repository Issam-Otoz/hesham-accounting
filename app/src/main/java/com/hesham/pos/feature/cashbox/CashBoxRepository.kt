package com.hesham.pos.feature.cashbox

import androidx.room.withTransaction
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.database.dao.DepositDao
import com.hesham.pos.core.database.dao.DocumentSequenceDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.domain.DocumentType
import com.hesham.pos.core.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CashBoxRepository @Inject constructor(
    private val database: AppDatabase,
    private val depositDao: DepositDao,
    private val salesInvoiceDao: SalesInvoiceDao,
    private val receiptDao: ReceiptDao,
    private val documentSequenceDao: DocumentSequenceDao,
) {
    private fun toRows(
        deposits: List<DepositEntity>,
        invoices: List<SalesInvoiceEntity>,
        receipts: List<ReceiptEntity>,
    ): List<CashBoxMovementRow> {
        val sources = (
            deposits.map { CashBoxSource.Deposit(it) } +
                invoices.map { CashBoxSource.SalesInvoice(it) } +
                receipts.map { CashBoxSource.Receipt(it) }
            ).sortedBy { it.date }
        var running = Money.ZERO
        return sources.map { source ->
            running += source.signedCashAmount
            CashBoxMovementRow(source, running)
        }
    }

    fun observeMovements(): Flow<List<CashBoxMovementRow>> =
        combine(depositDao.observeAll(), salesInvoiceDao.observeAll(), receiptDao.observeAll(), ::toRows)

    /** Designer note: "search here is by document number." */
    fun search(query: String): Flow<List<CashBoxMovementRow>> =
        if (query.isBlank()) {
            observeMovements()
        } else {
            observeMovements().map { rows -> rows.filter { it.source.documentNumber.contains(query, ignoreCase = true) } }
        }

    suspend fun movementsSnapshot(): List<CashBoxMovementRow> =
        toRows(depositDao.observeAll().first(), salesInvoiceDao.observeAll().first(), receiptDao.observeAll().first())

    suspend fun balanceAsOf(date: LocalDate): Money = balanceAsOf(movementsSnapshot(), date)

    suspend fun createDeposit(amount: Money, referenceNumber: String?, date: Instant): String =
        database.withTransaction {
            val number = documentSequenceDao.nextNumber(DocumentType.DEPOSIT, date.atZone(ZoneId.systemDefault()).toLocalDate())
            depositDao.insert(DepositEntity(number = number, date = date, amount = amount, referenceNumber = referenceNumber?.ifBlank { null }))
            number
        }

    suspend fun getDepositByNumber(number: String): DepositEntity? = depositDao.getByNumber(number)

    suspend fun getDepositById(id: Long): DepositEntity? = depositDao.getById(id)

    fun observeDepositById(id: Long): Flow<DepositEntity?> = depositDao.observeById(id)

    suspend fun updateDeposit(deposit: DepositEntity, amount: Money, referenceNumber: String?) {
        depositDao.update(deposit.copy(amount = amount, referenceNumber = referenceNumber?.ifBlank { null }))
    }

    suspend fun deleteDeposit(deposit: DepositEntity) {
        depositDao.delete(deposit)
    }

    companion object {
        /** Cash-box balance at the end of [date] (inclusive) — the last movement on or before that day, zero before any movement. */
        fun balanceAsOf(rows: List<CashBoxMovementRow>, date: LocalDate): Money {
            val endOfDay = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
            return rows.lastOrNull { it.source.date < endOfDay }?.balanceAfter ?: Money.ZERO
        }
    }
}
