package com.hesham.pos.feature.customers

import com.hesham.pos.core.database.dao.CustomerDao
import com.hesham.pos.core.database.dao.EntityCodeSequenceDao
import com.hesham.pos.core.database.dao.ReceiptDao
import com.hesham.pos.core.database.dao.SalesInvoiceDao
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.EntityCodeSequenceEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class CustomersRepository @Inject constructor(
    private val customerDao: CustomerDao,
    private val entityCodeSequenceDao: EntityCodeSequenceDao,
    private val salesInvoiceDao: SalesInvoiceDao,
    private val receiptDao: ReceiptDao,
) {
    fun observe(query: String): Flow<List<CustomerEntity>> =
        if (query.isBlank()) customerDao.observeAll() else customerDao.search(query)

    /** Invoices and receipts for the customer, merged and sorted newest-first. */
    fun observeStatement(customerId: Long): Flow<List<StatementEntry>> = combine(
        salesInvoiceDao.observeForCustomer(customerId),
        receiptDao.observeForCustomer(customerId),
    ) { invoices, receipts ->
        (invoices.map { StatementEntry.InvoiceEntry(it) } + receipts.map { StatementEntry.ReceiptEntry(it) })
            .sortedByDescending { it.date }
    }

    suspend fun getById(id: Long): CustomerEntity? = customerDao.getById(id)

    fun observeById(id: Long): Flow<CustomerEntity?> = customerDao.observeById(id)

    /** Non-consuming preview of the code the next new customer will get, e.g. "0C0001". */
    suspend fun previewNextCode(): String {
        val next = (entityCodeSequenceDao.lastSeq(EntityCodeSequenceEntity.CUSTOMER) ?: 0) + 1
        return "0C${next.toString().padStart(4, '0')}"
    }

    suspend fun create(name: String, phoneCountryCode: String?, phone: String?, address: String?, priceLevel: Int): Long {
        val code = entityCodeSequenceDao.nextCode(EntityCodeSequenceEntity.CUSTOMER, "0C")
        return customerDao.insert(
            CustomerEntity(
                code = code,
                name = name,
                phoneCountryCode = phoneCountryCode,
                phone = phone,
                address = address,
                priceLevel = priceLevel,
                balance = Money.ZERO,
                lastVisit = null,
                createdAt = Instant.now(),
            ),
        )
    }

    suspend fun update(
        customer: CustomerEntity,
        name: String,
        phoneCountryCode: String?,
        phone: String?,
        address: String?,
        priceLevel: Int,
    ) {
        customerDao.update(
            customer.copy(name = name, phoneCountryCode = phoneCountryCode, phone = phone, address = address, priceLevel = priceLevel),
        )
    }

    suspend fun delete(customer: CustomerEntity) {
        customerDao.delete(customer)
    }
}
