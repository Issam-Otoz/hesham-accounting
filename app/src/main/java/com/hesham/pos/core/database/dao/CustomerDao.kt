package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Insert
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE code = :code")
    suspend fun getByCode(code: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE id = :id")
    fun observeById(id: Long): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers ORDER BY name")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query(
        "SELECT * FROM customers WHERE name LIKE '%' || :query || '%' " +
            "OR code LIKE '%' || :query || '%' OR address LIKE '%' || :query || '%' ORDER BY name",
    )
    fun search(query: String): Flow<List<CustomerEntity>>

    @Query("UPDATE customers SET balance = :balance WHERE id = :id")
    suspend fun updateBalance(id: Long, balance: Money)

    @Query("UPDATE customers SET balance = :balance, lastVisit = :lastVisit WHERE id = :id")
    suspend fun updateBalanceAndLastVisit(id: Long, balance: Money, lastVisit: Instant)
}
