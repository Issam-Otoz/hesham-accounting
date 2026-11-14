package com.hesham.pos.feature.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.navigation.CustomerCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomerCardUiState(
    val customer: CustomerEntity? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class CustomerCardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CustomersRepository,
) : ViewModel() {

    private val customerId: Long = savedStateHandle.toRoute<CustomerCard>().id

    private val deleted = MutableStateFlow(false)

    /** Observes (not a one-shot fetch) so edits made elsewhere refresh this screen on return. */
    val uiState: StateFlow<CustomerCardUiState> = combine(
        repository.observeById(customerId),
        deleted,
    ) { customer, isDeleted -> CustomerCardUiState(customer, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerCardUiState())

    fun onDelete() {
        val customer = uiState.value.customer ?: return
        viewModelScope.launch {
            repository.delete(customer)
            deleted.value = true
        }
    }
}
