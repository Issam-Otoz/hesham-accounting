package com.hesham.pos.feature.receipts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.feature.customers.CustomersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NewReceiptUiState(
    val customerSearchQuery: String = "",
    val customerResults: List<CustomerEntity> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val amountInput: String = "",
    val conversionRateInput: String = "",
    val sypAmountInput: String = "",
    val createdReceiptNumber: String? = null,
) {
    val amountUsd: Money get() = amountInput.toMoneyOrNull() ?: Money.ZERO
    val conversionRate: Money? get() = conversionRateInput.toMoneyOrNull()
    val isSypEnabled: Boolean get() = PaymentSplitter.isSypEditable(conversionRate)
    val amountSyp: Money get() = sypAmountInput.toMoneyOrNull() ?: Money.ZERO
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class NewReceiptViewModel @Inject constructor(
    private val customersRepository: CustomersRepository,
    private val receiptsRepository: ReceiptsRepository,
) : ViewModel() {

    private val customerSearchQuery = MutableStateFlow("")
    private val selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val amountInput = MutableStateFlow("")
    private val conversionRateInput = MutableStateFlow("")
    private val sypAmountInput = MutableStateFlow("")
    private val createdReceiptNumber = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val customerResults = customerSearchQuery.flatMapLatest { customersRepository.observe(it) }

    private val pickCustomerState = combine(customerSearchQuery, customerResults, selectedCustomer) { q, r, s -> Triple(q, r, s) }
    private val amountState = combine(amountInput, conversionRateInput, sypAmountInput) { a, r, s -> Triple(a, r, s) }

    val uiState: StateFlow<NewReceiptUiState> = combine(
        pickCustomerState,
        amountState,
        createdReceiptNumber,
    ) { pickCustomer, amount, number ->
        NewReceiptUiState(
            customerSearchQuery = pickCustomer.first,
            customerResults = pickCustomer.second,
            selectedCustomer = pickCustomer.third,
            amountInput = amount.first,
            conversionRateInput = amount.second,
            sypAmountInput = amount.third,
            createdReceiptNumber = number,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewReceiptUiState())

    fun onCustomerSearchChange(query: String) {
        customerSearchQuery.value = query
    }

    fun selectCustomer(customer: CustomerEntity) {
        selectedCustomer.value = customer
    }

    fun onAmountChange(value: String) {
        amountInput.value = value
        val rate = conversionRateInput.value.toMoneyOrNull()
        if (PaymentSplitter.isSypEditable(rate)) {
            sypAmountInput.value = ((value.toMoneyOrNull() ?: Money.ZERO) * rate!!.amount).amount.toPlainString()
        }
    }

    fun onConversionRateChange(value: String) {
        conversionRateInput.value = value
        val rate = value.toMoneyOrNull()
        sypAmountInput.value = if (PaymentSplitter.isSypEditable(rate)) {
            ((amountInput.value.toMoneyOrNull() ?: Money.ZERO) * rate!!.amount).amount.toPlainString()
        } else {
            ""
        }
    }

    fun onSypAmountChange(value: String) {
        sypAmountInput.value = value
        val rate = conversionRateInput.value.toMoneyOrNull()
        if (PaymentSplitter.isSypEditable(rate)) {
            amountInput.value = ((value.toMoneyOrNull() ?: Money.ZERO) / rate!!).amount.toPlainString()
        }
    }

    fun confirmReceipt() {
        val state = uiState.value
        val customerId = state.selectedCustomer?.id ?: return
        viewModelScope.launch {
            val number = receiptsRepository.createReceipt(
                customerId = customerId,
                amountUsd = state.amountUsd,
                conversionRate = state.conversionRate ?: Money.ZERO,
            )
            createdReceiptNumber.value = number
        }
    }
}
