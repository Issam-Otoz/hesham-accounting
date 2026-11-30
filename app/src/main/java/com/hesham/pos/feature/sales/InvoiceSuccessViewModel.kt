package com.hesham.pos.feature.sales

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.database.entities.SalesInvoiceLineEntity
import com.hesham.pos.core.database.entities.fullPhoneNumber
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.feature.inventory.ItemsRepository
import com.hesham.pos.navigation.NewInvoiceSuccess
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Looks the invoice back up by its number (this screen is only ever given the number, not the id) so طباعة/إرسال can print it. */
data class InvoiceSuccessUiState(
    val invoice: SalesInvoiceEntity? = null,
    val customerName: String = "",
    val customerPhone: String? = null,
    val lines: List<SalesInvoiceLineEntity> = emptyList(),
    val items: Map<Long, ItemEntity> = emptyMap(),
)

@HiltViewModel
class InvoiceSuccessViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val salesRepository: SalesRepository,
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
) : ViewModel() {

    private val invoiceNumber: String = savedStateHandle.toRoute<NewInvoiceSuccess>().invoiceNumber

    private val _uiState = MutableStateFlow(InvoiceSuccessUiState())
    val uiState: StateFlow<InvoiceSuccessUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val invoice = salesRepository.getByNumber(invoiceNumber) ?: return@launch
            val lines = salesRepository.linesForInvoice(invoice.id)
            val customer = customersRepository.getById(invoice.customerId)
            val items = lines.mapNotNull { itemsRepository.getById(it.itemId) }.associateBy { it.id }
            _uiState.value = InvoiceSuccessUiState(invoice, customer?.name.orEmpty(), customer?.fullPhoneNumber(), lines, items)
        }
    }
}
