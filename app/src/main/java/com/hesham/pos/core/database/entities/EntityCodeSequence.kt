package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Drives flat, never-reused codes like "0C0001" (customers) or "0W0001" (items). */
@Entity(tableName = "entity_code_sequences")
data class EntityCodeSequenceEntity(
    @PrimaryKey val entityType: String,
    val lastSeq: Int,
) {
    companion object {
        const val CUSTOMER = "CUSTOMER"
        const val ITEM = "ITEM"
    }
}
