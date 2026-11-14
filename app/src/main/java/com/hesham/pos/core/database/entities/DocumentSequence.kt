package com.hesham.pos.core.database.entities

import androidx.room.Entity

/** Drives "{PREFIX}{YY}-{MM}{NNNN}" numbering; one row per (docType, yearMonth). */
@Entity(tableName = "document_sequences", primaryKeys = ["docType", "yearMonth"])
data class DocumentSequenceEntity(
    val docType: String,
    val yearMonth: String,
    val lastSeq: Int,
)
