package com.hesham.pos.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hesham.pos.core.domain.DocumentType
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentSequenceDaoTest {

    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun firstNumberOfTheMonthIsSequenceOne() = runTest {
        val number = database.documentSequenceDao().nextNumber(DocumentType.SALES_INVOICE, LocalDate.of(2026, 11, 14))
        assertEquals("INV26-110001", number)
    }

    @Test
    fun sequenceIncrementsWithinTheSameMonth() = runTest {
        val dao = database.documentSequenceDao()
        val date = LocalDate.of(2026, 11, 14)
        assertEquals("INV26-110001", dao.nextNumber(DocumentType.SALES_INVOICE, date))
        assertEquals("INV26-110002", dao.nextNumber(DocumentType.SALES_INVOICE, date))
        assertEquals("INV26-110003", dao.nextNumber(DocumentType.SALES_INVOICE, date))
    }

    @Test
    fun sequenceResetsForANewMonth() = runTest {
        val dao = database.documentSequenceDao()
        dao.nextNumber(DocumentType.SALES_INVOICE, LocalDate.of(2026, 11, 30))
        val firstOfDecember = dao.nextNumber(DocumentType.SALES_INVOICE, LocalDate.of(2026, 12, 1))
        assertEquals("INV26-120001", firstOfDecember)
    }

    @Test
    fun documentTypesHaveIndependentSequences() = runTest {
        val dao = database.documentSequenceDao()
        val date = LocalDate.of(2026, 11, 14)
        dao.nextNumber(DocumentType.SALES_INVOICE, date)
        dao.nextNumber(DocumentType.SALES_INVOICE, date)
        val firstReceipt = dao.nextNumber(DocumentType.RECEIPT, date)
        assertEquals("RI26-110001", firstReceipt)
    }
}
