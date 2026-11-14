package com.hesham.pos.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.hesham.pos.core.domain.DocumentNumberFormatter
import com.hesham.pos.core.domain.DocumentType
import java.time.LocalDate

@Dao
abstract class DocumentSequenceDao {

    @Query("SELECT lastSeq FROM document_sequences WHERE docType = :docType AND yearMonth = :yearMonth")
    abstract suspend fun lastSeq(docType: String, yearMonth: String): Int?

    @Query(
        "INSERT OR REPLACE INTO document_sequences (docType, yearMonth, lastSeq) " +
            "VALUES (:docType, :yearMonth, :newSeq)",
    )
    abstract suspend fun upsert(docType: String, yearMonth: String, newSeq: Int)

    /** Atomically reserves and formats the next number for [type] at [date]. */
    @Transaction
    open suspend fun nextNumber(type: DocumentType, date: LocalDate): String {
        val yearMonth = DocumentNumberFormatter.yearMonthKey(date)
        val nextSeq = (lastSeq(type.name, yearMonth) ?: 0) + 1
        upsert(type.name, yearMonth, nextSeq)
        return DocumentNumberFormatter.format(type, date, nextSeq)
    }
}
