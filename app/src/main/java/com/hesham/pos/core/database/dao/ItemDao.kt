package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.hesham.pos.core.database.entities.ItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun getById(id: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE id = :id")
    fun observeById(id: Long): Flow<ItemEntity?>

    @Query("SELECT * FROM items ORDER BY name")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE categoryId = :categoryId ORDER BY name")
    fun observeByCategory(categoryId: Long): Flow<List<ItemEntity>>

    @Query(
        "SELECT * FROM items WHERE name LIKE '%' || :query || '%' " +
            "OR code LIKE '%' || :query || '%' OR partNumber LIKE '%' || :query || '%' ORDER BY name",
    )
    fun search(query: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE qtyOnHand <= lowStockThreshold ORDER BY name")
    fun observeLowStock(): Flow<List<ItemEntity>>

    @Query("UPDATE items SET qtyOnHand = qtyOnHand + :delta, lastMovementAt = :movementAt WHERE id = :id")
    suspend fun adjustQty(id: Long, delta: Int, movementAt: Long)
}
