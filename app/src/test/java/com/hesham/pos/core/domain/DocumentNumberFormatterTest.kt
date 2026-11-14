package com.hesham.pos.core.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DocumentNumberFormatterTest {

    @Test
    fun `formats sales invoice number per designer spec`() {
        assertEquals(
            "INV26-110001",
            DocumentNumberFormatter.format(DocumentType.SALES_INVOICE, LocalDate.of(2026, 11, 14), 1),
        )
    }

    @Test
    fun `formats receipt number`() {
        assertEquals(
            "RI26-110042",
            DocumentNumberFormatter.format(DocumentType.RECEIPT, LocalDate.of(2026, 11, 1), 42),
        )
    }

    @Test
    fun `formats purchase invoice number`() {
        assertEquals(
            "B26-010005",
            DocumentNumberFormatter.format(DocumentType.PURCHASE_INVOICE, LocalDate.of(2026, 1, 1), 5),
        )
    }

    @Test
    fun `formats report number`() {
        assertEquals(
            "RE26-120099",
            DocumentNumberFormatter.format(DocumentType.REPORT, LocalDate.of(2026, 12, 1), 99),
        )
    }

    @Test
    fun `pads year, month, and sequence`() {
        assertEquals(
            "INV05-010001",
            DocumentNumberFormatter.format(DocumentType.SALES_INVOICE, LocalDate.of(2005, 1, 1), 1),
        )
    }

    @Test
    fun `sequence beyond 9999 is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentNumberFormatter.format(DocumentType.SALES_INVOICE, LocalDate.of(2026, 11, 1), 10000)
        }
    }

    @Test
    fun `sequence of zero is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentNumberFormatter.format(DocumentType.SALES_INVOICE, LocalDate.of(2026, 11, 1), 0)
        }
    }

    @Test
    fun `yearMonthKey combines two-digit year and month`() {
        assertEquals("2611", DocumentNumberFormatter.yearMonthKey(LocalDate.of(2026, 11, 14)))
    }
}
