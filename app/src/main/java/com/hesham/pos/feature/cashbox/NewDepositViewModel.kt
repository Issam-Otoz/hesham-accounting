package com.hesham.pos.feature.cashbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.domain.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Client: the amount field alone forced typing a raw "-" to record a withdrawal, which is
 * error-prone — داخل/خارج makes the direction an explicit choice instead. */
enum class CashBoxDirection { IN, OUT }

data class NewDepositUiState(
    val referenceNumberInput: String = "",
    val amountInput: String = "",
    val direction: CashBoxDirection = CashBoxDirection.IN,
    val date: Instant = Instant.now(),
    val createdDepositNumber: String? = null,
) {
    val amount: Money get() = amountInput.toMoneyOrNull() ?: Money.ZERO

    // A "دفعة" is an outward disbursement by default (see DepositEntity's doc comment), so the stored
    // amount must be negative for "داخل" and positive for "خارج" to land on the right side of the
    // cash-box ledger's running balance.
    val signedAmount: Money get() = if (direction == CashBoxDirection.IN) Money.ZERO - amount else amount
    val canConfirm: Boolean get() = amount > Money.ZERO
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

/** New cash-box movement ("دفعة") — Figma designer note: the reference # is free text the user types and can leave blank. */
@HiltViewModel
class NewDepositViewModel @Inject constructor(
    private val cashBoxRepository: CashBoxRepository,
) : ViewModel() {

    private val referenceNumberInput = MutableStateFlow("")
    private val amountInput = MutableStateFlow("")
    private val direction = MutableStateFlow(CashBoxDirection.IN)
    private val date = MutableStateFlow(Instant.now())
    private val createdDepositNumber = MutableStateFlow<String?>(null)

    val uiState: StateFlow<NewDepositUiState> = combine(
        referenceNumberInput,
        amountInput,
        direction,
        date,
        createdDepositNumber,
    ) { reference, amount, dir, d, number ->
        NewDepositUiState(reference, amount, dir, d, number)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewDepositUiState())

    fun onReferenceNumberChange(value: String) {
        referenceNumberInput.value = value
    }

    fun onAmountChange(value: String) {
        amountInput.value = value
    }

    fun onDirectionChange(value: CashBoxDirection) {
        direction.value = value
    }

    fun onDateChange(value: Instant) {
        date.value = value
    }

    fun confirmDeposit() {
        val state = uiState.value
        if (!state.canConfirm) return
        viewModelScope.launch {
            val number = cashBoxRepository.createDeposit(state.signedAmount, state.referenceNumberInput, state.date)
            createdDepositNumber.value = number
        }
    }
}
