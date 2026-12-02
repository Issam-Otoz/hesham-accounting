package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SalesInvoiceDao {

    @Insert
    suspend fun insertInvoice(invoice: SalesInvoiceEntity): Long

    @Insert
    suspend fun insertLines(lines: List<SalesInvoiceLineEntity>)

    @Transaction
    suspend fun insertWithLines(invoice: SalesInvoiceEntity, lines: List<SalesInvoiceLineEntity>): Long {
        val invoiceId = insertInvoice(invoice)
        insertLines(lines.map { it.copy(invoiceId = invoiceId) })
        return invoiceId
    }

    @Delete
    suspend fun delete(invoice: SalesInvoiceEntity)

    @Update
    suspend fun update(invoice: SalesInvoiceEntity)

    @Query("SELECT * FROM sales_invoices WHERE id = :id")
    suspend fun getById(id: Long): SalesInvoiceEntity?

    @Query("SELECT * FROM sales_invoices WHERE id = :id")
    fun observeById(id: Long): Flow<SalesInvoiceEntity?>

    @Query("SELECT * FROM sales_invoices WHERE number = :number")
    suspend fun getByNumber(number: String): SalesInvoiceEntity?

    @Query("SELECT * FROM sales_invoice_lines WHERE invoiceId = :invoiceId")
    suspend fun linesForInvoice(invoiceId: Long): List<SalesInvoiceLineEntity>

    @Query("SELECT * FROM sales_invoice_lines")
    fun observeAllLines(): Flow<List<SalesInvoiceLineEntity>>

    @Query("SELECT * FROM sales_invoices ORDER BY date DESC")
    fun observeAll(): Flow<List<SalesInvoiceEntity>>

    /** Designer note: "search here is by customer name or invoice number." */
    @Query(
        "SELECT sales_invoices.* FROM sales_invoices JOIN customers ON customers.id = sales_invoices.customerId " +
            "WHERE customers.name LIKE '%' || :query || '%' OR sales_invoices.number LIKE '%' || :query || '%' " +
            "ORDER BY sales_invoices.date DESC",
    )
    fun search(query: String): Flow<List<SalesInvoiceEntity>>

    @Query("SELECT * FROM sales_invoices WHERE customerId = :customerId ORDER BY date DESC")
    fun observeForCustomer(customerId: Long): Flow<List<SalesInvoiceEntity>>

    @Query(
        "SELECT sales_invoice_lines.* FROM sales_invoice_lines " +
            "JOIN sales_invoices ON sales_invoices.id = sales_invoice_lines.invoiceId " +
            "WHERE sales_invoice_lines.itemId = :itemId ORDER BY sales_invoices.date DESC",
    )
    fun observeLinesForItem(itemId: Long): Flow<List<SalesInvoiceLineEntity>>
}
