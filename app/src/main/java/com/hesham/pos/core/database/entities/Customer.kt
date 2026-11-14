package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/** Code is auto-sequential, e.g. "0C0001". Balance is cached; documents are the source of truth. */
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val phone: String?,
    val address: String?,
    val priceLevel: Int,
    val balance: Money,
    val lastVisit: Instant?,
    val createdAt: Instant,
)
