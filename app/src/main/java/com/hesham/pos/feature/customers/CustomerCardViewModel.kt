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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _uiState = MutableStateFlow(CustomerCardUiState())
    val uiState: StateFlow<CustomerCardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = CustomerCardUiState(customer = repository.getById(customerId))
        }
    }

    fun onDelete() {
        val customer = _uiState.value.customer ?: return
        viewModelScope.launch {
            repository.delete(customer)
            _uiState.value = _uiState.value.copy(deleted = true)
        }
    }
}
