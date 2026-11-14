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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _uiState = MutableStateFlow(InvoiceDetailUiState())
    val uiState: StateFlow<InvoiceDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val invoice = salesRepository.getById(invoiceId) ?: return@launch
            val lines = salesRepository.linesForInvoice(invoiceId)
            val customer = customersRepository.getById(invoice.customerId)
            val items = lines.mapNotNull { itemsRepository.getById(it.itemId) }.associateBy { it.id }
            _uiState.value = InvoiceDetailUiState(invoice = invoice, customer = customer, lines = lines, items = items)
        }
    }

    fun onDelete() {
        val invoice = _uiState.value.invoice ?: return
        viewModelScope.launch {
            salesRepository.deleteInvoice(invoice)
            _uiState.value = _uiState.value.copy(deleted = true)
        }
    }
}
