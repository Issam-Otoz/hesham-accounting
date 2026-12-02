package com.hesham.pos.core.domain

import java.time.LocalDate

enum class DocumentType(val prefix: String) {
    SALES_INVOICE("INV"),
    RECEIPT("RI"),
    PURCHASE_INVOICE("B"),
    REPORT("RE"),
    DEPOSIT("DEP"),
}

/**
 * Formats document numbers as "{PREFIX}{YY}-{MM}{NNNN}", e.g. "INV26-110001"
 * (year 2026, month 11, sequence 1). The sequence resets per document type per month
 * (see [com.hesham.pos.core.database.dao.DocumentSequenceDao] for the atomic counter).
 */
object DocumentNumberFormatter {

    fun format(type: DocumentType, date: LocalDate, sequence: Int): String {
        require(sequence in 1..9999) { "Sequence must be between 1 and 9999, was $sequence" }
        val yy = (date.year % 100).toString().padStart(2, '0')
        val mm = date.monthValue.toString().padStart(2, '0')
        val nnnn = sequence.toString().padStart(4, '0')
        return "${type.prefix}$yy-$mm$nnnn"
    }

    /** The "YYMM" key used to scope the sequence counter to a given month. */
    fun yearMonthKey(date: LocalDate): String {
        val yy = (date.year % 100).toString().padStart(2, '0')
        val mm = date.monthValue.toString().padStart(2, '0')
        return "$yy$mm"
    }
}
