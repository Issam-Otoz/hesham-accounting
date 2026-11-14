package com.hesham.pos.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.domain.Money
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerDaoTest {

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

    private fun newCustomer(code: String = "0C0001", name: String = "Ahmad") = CustomerEntity(
        code = code,
        name = name,
        phone = null,
        address = "Damascus",
        priceLevel = 1,
        balance = Money.ZERO,
        lastVisit = null,
        createdAt = Instant.now(),
    )

    @Test
    fun insertAndGetById_roundTripsAllFields() = runTest {
        val dao = database.customerDao()
        val id = dao.insert(newCustomer())
        val loaded = dao.getById(id)
        assertEquals("0C0001", loaded?.code)
        assertEquals("Ahmad", loaded?.name)
        assertEquals(0, loaded?.balance?.amount?.compareTo(Money.ZERO.amount))
    }

    @Test
    fun searchMatchesByNameCodeOrAddress() = runTest {
        val dao = database.customerDao()
        dao.insert(newCustomer(code = "0C0001", name = "Ahmad"))
        dao.insert(newCustomer(code = "0C0002", name = "Sara"))

        assertEquals(1, dao.search("Ahmad").first().size)
        assertEquals(1, dao.search("0C0002").first().size)
    }

    @Test
    fun searchByAddressMatchesAllCustomersWithThatAddress() = runTest {
        val dao = database.customerDao()
        dao.insert(newCustomer(code = "0C0001", name = "Ahmad"))
        dao.insert(newCustomer(code = "0C0002", name = "Sara"))

        assertEquals(2, dao.search("Damascus").first().size)
    }

    @Test
    fun updateBalance_persistsNewBalance() = runTest {
        val dao = database.customerDao()
        val id = dao.insert(newCustomer())

        dao.updateBalance(id, Money.of("42.500"))

        val loaded = dao.getById(id)
        assertEquals(0, loaded?.balance?.amount?.compareTo(Money.of("42.500").amount))
    }

    @Test
    fun delete_removesCustomer() = runTest {
        val dao = database.customerDao()
        val customer = newCustomer()
        val id = dao.insert(customer)
        dao.delete(customer.copy(id = id))

        assertNull(dao.getById(id))
    }
}
