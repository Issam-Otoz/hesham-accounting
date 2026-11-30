package com.hesham.pos.feature.receipts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.navigation.ReceiptEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptEditUiState(
    val receipt: ReceiptEntity? = null,
    val customerName: String = "",
    val amountInput: String = "",
    val conversionRateInput: String = "",
    val sypAmountInput: String = "",
    val saved: Boolean = false,
) {
    val amountUsd: Money get() = amountInput.toMoneyOrNull() ?: Money.ZERO
    val conversionRate: Money get() = conversionRateInput.toMoneyOrNull() ?: Money.ZERO
    val isSypEnabled: Boolean get() = PaymentSplitter.isSypEditable(conversionRateInput.toMoneyOrNull())
    val amountSyp: Money get() = sypAmountInput.toMoneyOrNull() ?: Money.ZERO
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class ReceiptEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val receiptsRepository: ReceiptsRepository,
    private val customersRepository: CustomersRepository,
) : ViewModel() {

    private val receiptId: Long = savedStateHandle.toRoute<ReceiptEdit>().receiptId

    private val _uiState = MutableStateFlow(ReceiptEditUiState())
    val uiState: StateFlow<ReceiptEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val receipt = receiptsRepository.getById(receiptId) ?: return@launch
            val customerName = customersRepository.getById(receipt.customerId)?.name.orEmpty()
            _uiState.value = ReceiptEditUiState(
                receipt = receipt,
                customerName = customerName,
                amountInput = receipt.amountUsd.amount.toPlainString(),
                conversionRateInput = receipt.conversionRate.amount.toPlainString(),
                sypAmountInput = receipt.amountSyp.amount.toPlainString(),
            )
        }
    }

    fun onAmountChange(value: String) {
        _uiState.update { state ->
            val rate = state.conversionRateInput.toMoneyOrNull()
            val syp = if (PaymentSplitter.isSypEditable(rate)) {
                ((value.toMoneyOrNull() ?: Money.ZERO) * rate!!.amount).amount.toPlainString()
            } else {
                state.sypAmountInput
            }
            state.copy(amountInput = value, sypAmountInput = syp)
        }
    }

    fun onConversionRateChange(value: String) {
        _uiState.update { state ->
            val rate = value.toMoneyOrNull()
            val syp = if (PaymentSplitter.isSypEditable(rate)) {
                ((state.amountInput.toMoneyOrNull() ?: Money.ZERO) * rate!!.amount).amount.toPlainString()
            } else {
                ""
            }
            state.copy(conversionRateInput = value, sypAmountInput = syp)
        }
    }

    fun onSypAmountChange(value: String) {
        _uiState.update { state ->
            val rate = state.conversionRateInput.toMoneyOrNull()
            val usd = if (PaymentSplitter.isSypEditable(rate)) {
                ((value.toMoneyOrNull() ?: Money.ZERO) / rate!!).amount.toPlainString()
            } else {
                state.amountInput
            }
            state.copy(sypAmountInput = value, amountInput = usd)
        }
    }

    fun onSave() {
        val state = _uiState.value
        val receipt = state.receipt ?: return
        viewModelScope.launch {
            receiptsRepository.updateReceipt(receipt, state.amountUsd, state.conversionRate)
            _uiState.update { it.copy(saved = true) }
        }
    }
}
