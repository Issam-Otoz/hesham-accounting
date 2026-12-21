package com.hesham.pos.feature.sales

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.feature.inventory.ItemsRepository
import com.hesham.pos.navigation.InvoiceDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InvoiceDetailUiState(
    val invoice: SalesInvoiceEntity? = null,
    val customer: CustomerEntity? = null,
    val lines: List<SalesInvoiceLineEntity> = emptyList(),
    val items: Map<Long, ItemEntity> = emptyMap(),
    val deleted: Boolean = false,
)

@HiltViewModel
class InvoiceDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val salesRepository: SalesRepository,
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
) : ViewModel() {

    private val invoiceId: Long = savedStateHandle.toRoute<InvoiceDetail>().invoiceId

    private val customer = MutableStateFlow<CustomerEntity?>(null)
    private val deleted = MutableStateFlow(false)

    private val invoiceFlow = salesRepository.observeById(invoiceId)

    // Client: تعديل now edits line items too, not just payment, so the lines/items table must
    // refresh on return the same way the invoice row itself already did — re-fetched every time
    // the invoice row changes (updateInvoiceWithLines touches both in one transaction), not just once.
    private val linesAndItems = invoiceFlow.map { invoice ->
        if (invoice == null) {
            emptyList<SalesInvoiceLineEntity>() to emptyMap()
        } else {
            val invoiceLines = salesRepository.linesForInvoice(invoiceId)
            invoiceLines to invoiceLines.mapNotNull { itemsRepository.getById(it.itemId) }.associateBy { it.id }
        }
    }

    val uiState: StateFlow<InvoiceDetailUiState> = combine(
        invoiceFlow,
        customer,
        linesAndItems,
        deleted,
    ) { invoice, c, linesItems, isDeleted -> InvoiceDetailUiState(invoice, c, linesItems.first, linesItems.second, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvoiceDetailUiState())

    init {
        viewModelScope.launch {
            val invoice = salesRepository.getById(invoiceId) ?: return@launch
            customer.value = customersRepository.getById(invoice.customerId)
        }
    }

    fun onDelete() {
        val invoice = uiState.value.invoice ?: return
        viewModelScope.launch {
            salesRepository.deleteInvoice(invoice)
            deleted.value = true
        }
    }
}
