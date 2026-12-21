package com.hesham.pos.feature.receipts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentCurrency
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.core.domain.toSyp
import com.hesham.pos.core.ui.formatSyp
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.feature.customers.CustomersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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
    /** null until chosen on the screen that opens every new receipt. */
    val currency: PaymentCurrency? = null,
    val amountInput: String = "",
    val conversionRateInput: String = "",
    val sypAmountInput: String = "",
    val createdReceiptNumber: String? = null,
) {
    val cash: ReceiptCashInputs
        get() = ReceiptCashInputs(currency ?: PaymentCurrency.USD, amountInput, conversionRateInput, sypAmountInput)

    val isSypMode: Boolean get() = currency == PaymentCurrency.SYP
    val isSypEnabled: Boolean get() = cash.isSypEnabled

    /** Dollar mode: the pounds for the dollar value typed in "نقد سوري", shown under that field. */
    val sypEquivalent: Money? get() = if (!isSypMode && cash.amountSyp > Money.ZERO) cash.amountSyp else null

    /** The customer's balance as this receipt shows it (pounds in pounds mode). */
    fun formatBalance(balance: Money): String {
        val rate = cash.rate
        return if (isSypMode && rate != null) balance.toSyp(rate).formatSyp() else balance.formatUsd()
    }
}

@HiltViewModel
class NewReceiptViewModel @Inject constructor(
    private val customersRepository: CustomersRepository,
    private val receiptsRepository: ReceiptsRepository,
) : ViewModel() {

    private val customerSearchQuery = MutableStateFlow("")
    private val selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val currency = MutableStateFlow<PaymentCurrency?>(null)
    private val amountInput = MutableStateFlow("")
    private val conversionRateInput = MutableStateFlow("")
    private val sypAmountInput = MutableStateFlow("")
    private val createdReceiptNumber = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val customerResults = customerSearchQuery.flatMapLatest { customersRepository.observe(it) }

    private val pickCustomerState = combine(customerSearchQuery, customerResults, selectedCustomer) { q, r, s -> Triple(q, r, s) }
    private val amountState = combine(amountInput, conversionRateInput, sypAmountInput, currency) { a, r, s, c -> AmountSnapshot(a, r, s, c) }

    val uiState: StateFlow<NewReceiptUiState> = combine(
        pickCustomerState,
        amountState,
        createdReceiptNumber,
    ) { pickCustomer, amount, number ->
        NewReceiptUiState(
            customerSearchQuery = pickCustomer.first,
            customerResults = pickCustomer.second,
            selectedCustomer = pickCustomer.third,
            currency = amount.currency,
            amountInput = amount.usd,
            conversionRateInput = amount.rate,
            sypAmountInput = amount.syp,
            createdReceiptNumber = number,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewReceiptUiState())

    /** Same rules as a new invoice's opening screen: pounds needs a valid rate. */
    fun chooseCurrency(choice: PaymentCurrency, rateInput: String) {
        if (choice == PaymentCurrency.SYP && !PaymentSplitter.isSypEditable(rateInput.toMoneyOrNull())) return
        currency.value = choice
        if (choice == PaymentCurrency.SYP) conversionRateInput.value = rateInput
    }

    fun onCustomerSearchChange(query: String) {
        customerSearchQuery.value = query
    }

    fun selectCustomer(customer: CustomerEntity) {
        selectedCustomer.value = customer
    }

    /**
     * Dollar cash and the pounds part are independent, additive amounts — the customer can pay
     * part in each at once (client feedback), so editing one never overwrites the other.
     */
    fun onAmountChange(value: String) {
        amountInput.value = value
    }

    fun onConversionRateChange(value: String) {
        conversionRateInput.value = value
        if (!PaymentSplitter.isSypEditable(value.toMoneyOrNull())) {
            sypAmountInput.value = ""
        }
    }

    fun onSypAmountChange(value: String) {
        sypAmountInput.value = value
    }

    fun confirmReceipt() {
        val state = uiState.value
        val customerId = state.selectedCustomer?.id ?: return
        val cash = state.cash
        viewModelScope.launch {
            val number = receiptsRepository.createReceipt(
                customerId = customerId,
                amountUsd = cash.amountUsd,
                conversionRate = cash.conversionRate,
                amountSyp = cash.amountSyp,
                currency = cash.currency,
            )
            createdReceiptNumber.value = number
        }
    }
}

private data class AmountSnapshot(val usd: String, val rate: String, val syp: String, val currency: PaymentCurrency?)
