package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.hesham.pos.core.database.entities.DepositEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DepositDao {

    @Insert
    suspend fun insert(deposit: DepositEntity): Long

    @Delete
    suspend fun delete(deposit: DepositEntity)

    @Query("SELECT * FROM deposits WHERE id = :id")
    suspend fun getById(id: Long): DepositEntity?

    @Query("SELECT * FROM deposits WHERE number = :number")
    suspend fun getByNumber(number: String): DepositEntity?

    @Query("SELECT * FROM deposits ORDER BY date ASC")
    fun observeAll(): Flow<List<DepositEntity>>
}
