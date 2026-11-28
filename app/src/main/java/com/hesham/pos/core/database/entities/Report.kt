package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
enum class ReportType { SALES, PROFIT, INVENTORY, DEBT }

/** Number format "RE{YY}-{MM}{NNNN}". filtersJson holds the saved filter inputs for re-display. */
@Entity(tableName = "reports", indices = [Index("number", unique = true)])
data class ReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val type: ReportType,
    val filtersJson: String,
    val createdAt: Instant,
)
