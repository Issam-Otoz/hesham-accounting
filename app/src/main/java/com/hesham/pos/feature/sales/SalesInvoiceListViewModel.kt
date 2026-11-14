package com.hesham.pos.feature.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.feature.customers.CustomersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SalesInvoiceListUiState(
    val invoices: List<SalesInvoiceEntity> = emptyList(),
    val customerNames: Map<Long, String> = emptyMap(),
)

@HiltViewModel
class SalesInvoiceListViewModel @Inject constructor(
    salesRepository: SalesRepository,
    customersRepository: CustomersRepository,
) : ViewModel() {

    private val customerNames = customersRepository.observe("").map { customers -> customers.associate { it.id to it.name } }

    val uiState: StateFlow<SalesInvoiceListUiState> = combine(
        salesRepository.observeAll(),
        customerNames,
    ) { invoices, names -> SalesInvoiceListUiState(invoices, names) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalesInvoiceListUiState())
}
