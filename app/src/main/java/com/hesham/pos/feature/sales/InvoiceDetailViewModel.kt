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
    private val lines = MutableStateFlow<List<SalesInvoiceLineEntity>>(emptyList())
    private val items = MutableStateFlow<Map<Long, ItemEntity>>(emptyMap())
    private val deleted = MutableStateFlow(false)

    /** Observes (not a one-shot fetch) so an edit made via تعديل refreshes this screen on return. */
    val uiState: StateFlow<InvoiceDetailUiState> = combine(
        salesRepository.observeById(invoiceId),
        customer,
        lines,
        items,
        deleted,
    ) { invoice, c, l, i, isDeleted -> InvoiceDetailUiState(invoice, c, l, i, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvoiceDetailUiState())

    init {
        viewModelScope.launch {
            val invoice = salesRepository.getById(invoiceId) ?: return@launch
            val invoiceLines = salesRepository.linesForInvoice(invoiceId)
            customer.value = customersRepository.getById(invoice.customerId)
            lines.value = invoiceLines
            items.value = invoiceLines.mapNotNull { itemsRepository.getById(it.itemId) }.associateBy { it.id }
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
