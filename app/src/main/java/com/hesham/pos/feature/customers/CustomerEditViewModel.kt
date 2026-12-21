package com.hesham.pos.feature.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.navigation.CustomerEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerEditUiState(
    val code: String = "",
    val suggestedCode: String = "",
    val codeError: Boolean = false,
    val name: String = "",
    val phoneCountryCode: String = "963",
    val phone: String = "",
    val address: String = "",
    val priceLevel: Int = 1,
    val isEditing: Boolean = false,
    val saved: Boolean = false,
)

@HiltViewModel
class CustomerEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CustomersRepository,
) : ViewModel() {

    private val customerId: Long? = savedStateHandle.toRoute<CustomerEdit>().id

    private val _uiState = MutableStateFlow(CustomerEditUiState(isEditing = customerId != null))
    val uiState: StateFlow<CustomerEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (customerId != null) {
                repository.getById(customerId)?.let { customer ->
                    _uiState.update {
                        it.copy(
                            code = customer.code,
                            name = customer.name,
                            phoneCountryCode = customer.phoneCountryCode.orEmpty(),
                            phone = customer.phone.orEmpty(),
                            address = customer.address.orEmpty(),
                            priceLevel = customer.priceLevel,
                        )
                    }
                }
            } else {
                val suggested = repository.previewNextCode()
                _uiState.update { it.copy(code = suggested, suggestedCode = suggested) }
            }
        }
    }

    fun onCodeChange(value: String) = _uiState.update { it.copy(code = value, codeError = false) }
    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onPhoneCountryCodeChange(value: String) = _uiState.update { it.copy(phoneCountryCode = value) }
    fun onPhoneChange(value: String) = _uiState.update { it.copy(phone = value) }
    fun onAddressChange(value: String) = _uiState.update { it.copy(address = value) }
    fun onPriceLevelChange(value: Int) = _uiState.update { it.copy(priceLevel = value) }

    fun onSave() {
        val state = _uiState.value
        viewModelScope.launch {
            val countryCode = state.phoneCountryCode.ifBlank { null }
            if (customerId != null) {
                repository.getById(customerId)?.let { existing ->
                    repository.update(existing, state.name, countryCode, state.phone.ifBlank { null }, state.address.ifBlank { null }, state.priceLevel)
                }
                _uiState.update { it.copy(saved = true) }
            } else {
                if (state.code.isBlank() || repository.isCodeTaken(state.code)) {
                    _uiState.update { it.copy(codeError = true) }
                    return@launch
                }
                // Client: only actually using the suggested default consumes the auto-sequence —
                // a custom code must not advance it, so the same default is offered again next time.
                if (state.code == state.suggestedCode) {
                    repository.create(state.name, countryCode, state.phone.ifBlank { null }, state.address.ifBlank { null }, state.priceLevel)
                } else {
                    repository.createWithCode(state.code, state.name, countryCode, state.phone.ifBlank { null }, state.address.ifBlank { null }, state.priceLevel)
                }
                _uiState.update { it.copy(saved = true) }
            }
        }
    }
}
