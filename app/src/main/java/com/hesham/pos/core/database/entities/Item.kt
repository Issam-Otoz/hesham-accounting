package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/** Code is auto-sequential, e.g. "0W0001". Three customer-facing price levels. */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("categoryId"), Index("code", unique = true)],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val partNumber: String?,
    val name: String,
    val categoryId: Long,
    val avgCost: Money,
    val price1: Money,
    val price2: Money,
    val price3: Money,
    val qtyOnHand: Int,
    val lowStockThreshold: Int,
    val openingQty: Int,
    val imagePath: String?,
    val lastMovementAt: Instant?,
)
