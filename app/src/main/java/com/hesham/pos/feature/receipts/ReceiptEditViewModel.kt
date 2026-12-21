package com.hesham.pos.feature.receipts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentCurrency
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.navigation.ReceiptEdit
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val preloaded: PreloadedReceiptSyp? = null,
    val saved: Boolean = false,
) {
    val currency: PaymentCurrency get() = receipt?.currency ?: PaymentCurrency.USD
    val cash: ReceiptCashInputs
        get() = ReceiptCashInputs(currency, amountInput, conversionRateInput, sypAmountInput, preloaded)
    val isSypMode: Boolean get() = currency == PaymentCurrency.SYP
    val isSypEnabled: Boolean get() = cash.isSypEnabled
    val sypEquivalent: Money? get() = if (!isSypMode && cash.amountSyp > Money.ZERO) cash.amountSyp else null
}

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
            val rateText = receipt.conversionRate.amount.toPlainString()
            val sypField = when {
                receipt.amountSyp <= Money.ZERO -> ""
                // Pounds receipt: the field is pounds.
                receipt.currency == PaymentCurrency.SYP -> receipt.amountSyp.amount.stripTrailingZeros().toPlainString()
                // Dollar receipt: the field is the dollar value of the pounds paid.
                PaymentSplitter.isSypEditable(receipt.conversionRate) ->
                    (receipt.amountSyp / receipt.conversionRate).amount.stripTrailingZeros().toPlainString()
                else -> ""
            }
            _uiState.value = ReceiptEditUiState(
                receipt = receipt,
                customerName = customerName,
                amountInput = receipt.amountUsd.amount.toPlainString(),
                conversionRateInput = rateText,
                sypAmountInput = sypField,
                preloaded = PreloadedReceiptSyp(sypField, rateText, receipt.amountSyp),
            )
        }
    }

    fun onAmountChange(value: String) {
        _uiState.update { it.copy(amountInput = value) }
    }

    fun onConversionRateChange(value: String) {
        _uiState.update { state ->
            val syp = if (PaymentSplitter.isSypEditable(value.toMoneyOrNull())) state.sypAmountInput else ""
            state.copy(conversionRateInput = value, sypAmountInput = syp)
        }
    }

    fun onSypAmountChange(value: String) {
        _uiState.update { it.copy(sypAmountInput = value) }
    }

    fun onSave() {
        val state = _uiState.value
        val receipt = state.receipt ?: return
        val cash = state.cash
        viewModelScope.launch {
            receiptsRepository.updateReceipt(receipt, cash.amountUsd, cash.conversionRate, cash.amountSyp)
            _uiState.update { it.copy(saved = true) }
        }
    }
}
