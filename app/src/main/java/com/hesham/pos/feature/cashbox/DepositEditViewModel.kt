package com.hesham.pos.feature.cashbox

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.navigation.DepositEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DepositEditUiState(
    val deposit: DepositEntity? = null,
    val amountInput: String = "",
    val referenceNumberInput: String = "",
    val direction: CashBoxDirection = CashBoxDirection.IN,
    val saved: Boolean = false,
) {
    val amount: Money get() = amountInput.toMoneyOrNull() ?: Money.ZERO

    // See NewDepositUiState.signedAmount: a stored amount is negative for "داخل", positive for "خارج".
    val signedAmount: Money get() = if (direction == CashBoxDirection.IN) Money.ZERO - amount else amount
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class DepositEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cashBoxRepository: CashBoxRepository,
) : ViewModel() {

    private val depositId: Long = savedStateHandle.toRoute<DepositEdit>().depositId

    private val _uiState = MutableStateFlow(DepositEditUiState())
    val uiState: StateFlow<DepositEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val deposit = cashBoxRepository.getDepositById(depositId) ?: return@launch
            val direction = if (deposit.amount < Money.ZERO) CashBoxDirection.IN else CashBoxDirection.OUT
            _uiState.value = DepositEditUiState(
                deposit = deposit,
                amountInput = deposit.amount.amount.abs().toPlainString(),
                referenceNumberInput = deposit.referenceNumber.orEmpty(),
                direction = direction,
            )
        }
    }

    fun onAmountChange(value: String) {
        _uiState.update { it.copy(amountInput = value) }
    }

    fun onReferenceNumberChange(value: String) {
        _uiState.update { it.copy(referenceNumberInput = value) }
    }

    fun onDirectionChange(value: CashBoxDirection) {
        _uiState.update { it.copy(direction = value) }
    }

    fun onSave() {
        val state = _uiState.value
        val deposit = state.deposit ?: return
        viewModelScope.launch {
            cashBoxRepository.updateDeposit(deposit, state.signedAmount, state.referenceNumberInput)
            _uiState.update { it.copy(saved = true) }
        }
    }
}
