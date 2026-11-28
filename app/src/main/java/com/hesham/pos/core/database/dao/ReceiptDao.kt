package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.hesham.pos.core.database.entities.ReceiptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {

    @Insert
    suspend fun insert(receipt: ReceiptEntity): Long

    @Update
    suspend fun update(receipt: ReceiptEntity)

    @Delete
    suspend fun delete(receipt: ReceiptEntity)

    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getById(id: Long): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE number = :number")
    suspend fun getByNumber(number: String): ReceiptEntity?

    @Query("SELECT * FROM receipts WHERE id = :id")
    fun observeById(id: Long): Flow<ReceiptEntity?>

    @Query("SELECT * FROM receipts ORDER BY date DESC")
    fun observeAll(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE customerId = :customerId ORDER BY date DESC")
    fun observeForCustomer(customerId: Long): Flow<List<ReceiptEntity>>

    /** Designer note: "search here is by customer name or receipt number." */
    @Query(
        "SELECT receipts.* FROM receipts JOIN customers ON customers.id = receipts.customerId " +
            "WHERE customers.name LIKE '%' || :query || '%' OR receipts.number LIKE '%' || :query || '%' " +
            "ORDER BY receipts.date DESC",
    )
    fun search(query: String): Flow<List<ReceiptEntity>>
}
