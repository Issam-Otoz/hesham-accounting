package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.hesham.pos.core.database.entities.PurchaseInvoiceEntity
import com.hesham.pos.core.database.entities.PurchaseLineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseInvoiceDao {

    @Insert
    suspend fun insertInvoice(invoice: PurchaseInvoiceEntity): Long

    @Insert
    suspend fun insertLines(lines: List<PurchaseLineEntity>)

    @Update
    suspend fun updateInvoice(invoice: PurchaseInvoiceEntity)

    @Update
    suspend fun updateLine(line: PurchaseLineEntity)

    @Delete
    suspend fun deleteInvoice(invoice: PurchaseInvoiceEntity)

    @Query("SELECT * FROM purchase_lines WHERE id = :lineId")
    suspend fun getLineById(lineId: Long): PurchaseLineEntity?

    /** Most-recently-dated purchase line for [itemId] — the only one that can be safely edited/deleted. */
    @Query(
        "SELECT purchase_lines.id FROM purchase_lines " +
            "JOIN purchase_invoices ON purchase_invoices.id = purchase_lines.purchaseId " +
            "WHERE purchase_lines.itemId = :itemId " +
            "ORDER BY purchase_invoices.date DESC, purchase_lines.id DESC LIMIT 1",
    )
    suspend fun latestLineIdForItem(itemId: Long): Long?

    @Transaction
    suspend fun insertWithLines(invoice: PurchaseInvoiceEntity, lines: List<PurchaseLineEntity>): Long {
        val purchaseId = insertInvoice(invoice)
        insertLines(lines.map { it.copy(purchaseId = purchaseId) })
        return purchaseId
    }

    @Query("SELECT * FROM purchase_lines WHERE purchaseId = :purchaseId")
    suspend fun linesForPurchase(purchaseId: Long): List<PurchaseLineEntity>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id")
    suspend fun getById(id: Long): PurchaseInvoiceEntity?

    @Query("SELECT * FROM purchase_invoices ORDER BY date DESC")
    fun observeAll(): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT * FROM purchase_lines")
    fun observeAllLines(): Flow<List<PurchaseLineEntity>>

    @Query(
        "SELECT purchase_lines.* FROM purchase_lines " +
            "JOIN purchase_invoices ON purchase_invoices.id = purchase_lines.purchaseId " +
            "WHERE purchase_lines.itemId = :itemId ORDER BY purchase_invoices.date DESC",
    )
    fun observeLinesForItem(itemId: Long): Flow<List<PurchaseLineEntity>>
}
