package com.hesham.pos.feature.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.dao.InvoiceLineItemInfo
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.navigation.CustomerStatement
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomerStatementUiState(
    val customer: CustomerEntity? = null,
    val entries: List<StatementEntry> = emptyList(),
    val query: String = "",
)

@HiltViewModel
class CustomerStatementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: CustomersRepository,
) : ViewModel() {

    private val customerId: Long = savedStateHandle.toRoute<CustomerStatement>().customerId
    private val customer = MutableStateFlow<CustomerEntity?>(null)
    private val query = MutableStateFlow("")

    val uiState: StateFlow<CustomerStatementUiState> = combine(
        customer,
        repository.observeStatement(customerId),
        repository.observeLineItemInfo(customerId),
        query,
    ) { c, entries, lineItems, currentQuery ->
        val lineItemsByInvoiceId = lineItems.groupBy { it.invoiceId }
        CustomerStatementUiState(
            customer = c,
            // Client: search must match item name, item code, invoice number, or receipt number.
            entries = entries.filter { entry -> matches(entry, lineItemsByInvoiceId, currentQuery) },
            query = currentQuery,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerStatementUiState())

    private fun matches(
        entry: StatementEntry,
        lineItemsByInvoiceId: Map<Long, List<InvoiceLineItemInfo>>,
        query: String,
    ): Boolean {
        if (query.isBlank()) return true
        if (entry.number.contains(query, ignoreCase = true)) return true
        val invoiceId = (entry as? StatementEntry.InvoiceEntry)?.invoice?.id ?: return false
        return lineItemsByInvoiceId[invoiceId].orEmpty().any {
            it.itemCode.contains(query, ignoreCase = true) || it.itemName.contains(query, ignoreCase = true)
        }
    }

    init {
        viewModelScope.launch {
            customer.value = repository.getById(customerId)
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }
}
