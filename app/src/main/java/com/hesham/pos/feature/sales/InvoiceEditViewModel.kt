package com.hesham.pos.feature.sales

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.navigation.InvoiceEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InvoiceEditUiState(
    val invoice: SalesInvoiceEntity? = null,
    val customerName: String = "",
    val cashUsdInput: String = "",
    val conversionRateInput: String = "",
    val cashSypInput: String = "",
    val saved: Boolean = false,
) {
    val cashUsd: Money get() = cashUsdInput.toMoneyOrNull() ?: Money.ZERO
    val conversionRate: Money get() = conversionRateInput.toMoneyOrNull() ?: Money.ZERO
    val isSypEnabled: Boolean get() = PaymentSplitter.isSypEditable(conversionRateInput.toMoneyOrNull())
    val cashSyp: Money get() = cashSypInput.toMoneyOrNull() ?: Money.ZERO
    val debtUsd: Money get() = PaymentSplitter.manualEntry(invoice?.totalUsd ?: Money.ZERO, cashUsd, cashSyp, conversionRate).debtUsd
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

/** Scoped like Purchase/Receipt edit: payment split only, items/qty stay as sold (designer note: invoice detail needs تعديل). */
@HiltViewModel
class InvoiceEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val salesRepository: SalesRepository,
    private val customersRepository: CustomersRepository,
) : ViewModel() {

    private val invoiceId: Long = savedStateHandle.toRoute<InvoiceEdit>().invoiceId

    private val _uiState = MutableStateFlow(InvoiceEditUiState())
    val uiState: StateFlow<InvoiceEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val invoice = salesRepository.getById(invoiceId) ?: return@launch
            val customerName = customersRepository.getById(invoice.customerId)?.name.orEmpty()
            _uiState.value = InvoiceEditUiState(
                invoice = invoice,
                customerName = customerName,
                cashUsdInput = invoice.paidUsdCash.amount.toPlainString(),
                conversionRateInput = invoice.conversionRate.amount.toPlainString(),
                cashSypInput = invoice.paidSypCash.amount.toPlainString(),
            )
        }
    }

    fun onCashUsdChange(value: String) {
        _uiState.update { it.copy(cashUsdInput = value) }
    }

    fun onConversionRateChange(value: String) {
        _uiState.update { state ->
            val syp = if (PaymentSplitter.isSypEditable(value.toMoneyOrNull())) state.cashSypInput else ""
            state.copy(conversionRateInput = value, cashSypInput = syp)
        }
    }

    fun onCashSypChange(value: String) {
        _uiState.update { it.copy(cashSypInput = value) }
    }

    fun onSave() {
        val state = _uiState.value
        val invoice = state.invoice ?: return
        viewModelScope.launch {
            if (salesRepository.updateInvoice(invoice, state.conversionRate, state.cashUsd, state.cashSyp)) {
                _uiState.update { it.copy(saved = true) }
            }
        }
    }
}
