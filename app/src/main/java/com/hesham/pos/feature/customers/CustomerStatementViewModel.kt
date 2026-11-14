package com.hesham.pos.feature.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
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
)

@HiltViewModel
class CustomerStatementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: CustomersRepository,
) : ViewModel() {

    private val customerId: Long = savedStateHandle.toRoute<CustomerStatement>().customerId
    private val customer = MutableStateFlow<CustomerEntity?>(null)

    val uiState: StateFlow<CustomerStatementUiState> = combine(
        customer,
        repository.observeStatement(customerId),
    ) { c, entries -> CustomerStatementUiState(c, entries) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerStatementUiState())

    init {
        viewModelScope.launch {
            customer.value = repository.getById(customerId)
        }
    }
}
