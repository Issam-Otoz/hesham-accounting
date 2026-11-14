package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class EntityCodeSequenceDao {

    @Query("SELECT lastSeq FROM entity_code_sequences WHERE entityType = :entityType")
    abstract suspend fun lastSeq(entityType: String): Int?

    @Query("INSERT OR REPLACE INTO entity_code_sequences (entityType, lastSeq) VALUES (:entityType, :newSeq)")
    abstract suspend fun upsert(entityType: String, newSeq: Int)

    /** Atomically reserves and formats the next code for [entityType], e.g. "0C0001". */
    @Transaction
    open suspend fun nextCode(entityType: String, prefix: String): String {
        val nextSeq = (lastSeq(entityType) ?: 0) + 1
        upsert(entityType, nextSeq)
        return "$prefix${nextSeq.toString().padStart(4, '0')}"
    }
}
