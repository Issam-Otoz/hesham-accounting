package com.hesham.pos.feature.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentSplitter
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.feature.inventory.CategoriesRepository
import com.hesham.pos.feature.inventory.ItemsRepository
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewInvoiceUiState(
    val customerSearchQuery: String = "",
    val customerResults: List<CustomerEntity> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: Long? = null,
    val allItems: List<ItemEntity> = emptyList(),
    val cartQuantities: Map<Long, Int> = emptyMap(),
    val cartPrices: Map<Long, Money> = emptyMap(),
    val conversionRateInput: String = "",
    val cashUsdInput: String = "",
    val cashSypInput: String = "",
    val debtUsd: Money = Money.ZERO,
    val createdInvoiceNumber: String? = null,
) {
    val itemsInSelectedCategory: List<ItemEntity>
        get() = if (selectedCategoryId == null) allItems else allItems.filter { it.categoryId == selectedCategoryId }

    val cartLines: List<CartLine>
        get() = allItems.mapNotNull { item ->
            val qty = cartQuantities[item.id] ?: 0
            if (qty <= 0) return@mapNotNull null
            CartLine(item, qty, cartPrices[item.id] ?: defaultPriceFor(item))
        }

    val cartTotal: Money get() = cartLines.fold(Money.ZERO) { acc, line -> acc + line.lineTotal }

    val conversionRate: Money? get() = conversionRateInput.toMoneyOrNull()
    val cashUsd: Money get() = cashUsdInput.toMoneyOrNull() ?: Money.ZERO
    val cashSyp: Money get() = cashSypInput.toMoneyOrNull() ?: Money.ZERO
    val isSypEditable: Boolean get() = PaymentSplitter.isSypEditable(conversionRate)

    fun defaultPriceFor(item: ItemEntity): Money = when (selectedCustomer?.priceLevel) {
        2 -> item.price2
        3 -> item.price3
        else -> item.price1
    }
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class NewInvoiceViewModel @Inject constructor(
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
    private val salesRepository: SalesRepository,
) : ViewModel() {

    private val customerSearchQuery = MutableStateFlow("")
    private val selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val cartQuantities = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val cartPrices = MutableStateFlow<Map<Long, Money>>(emptyMap())
    private val conversionRateInput = MutableStateFlow("")
    private val cashUsdInput = MutableStateFlow("")
    private val cashSypInput = MutableStateFlow("")
    private val debtUsd = MutableStateFlow(Money.ZERO)
    private val createdInvoiceNumber = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val customerResults = customerSearchQuery.flatMapLatest { customersRepository.observe(it) }

    private val allItems = itemsRepository.observe("")
    private val categories = categoriesRepository.observeAll()

    private val pickCustomerState = combine(customerSearchQuery, customerResults, selectedCustomer) { query, results, selected ->
        Triple(query, results, selected)
    }

    private val cartState = combine(allItems, categories, selectedCategoryId, cartQuantities, cartPrices) {
            items, cats, categoryId, quantities, prices ->
        CartSnapshot(items, cats, categoryId, quantities, prices)
    }

    private val paymentState = combine(
        conversionRateInput,
        cashUsdInput,
        cashSypInput,
        debtUsd,
    ) { rate, usd, syp, debt -> PaymentInputSnapshot(rate, usd, syp, debt) }

    val uiState: StateFlow<NewInvoiceUiState> = combine(
        pickCustomerState,
        cartState,
        paymentState,
        createdInvoiceNumber,
    ) { pickCustomer, cart, payment, invoiceNumber ->
        NewInvoiceUiState(
            customerSearchQuery = pickCustomer.first,
            customerResults = pickCustomer.second,
            selectedCustomer = pickCustomer.third,
            categories = cart.categories,
            selectedCategoryId = cart.selectedCategoryId,
            allItems = cart.items,
            cartQuantities = cart.quantities,
            cartPrices = cart.prices,
            conversionRateInput = payment.rate,
            cashUsdInput = payment.usd,
            cashSypInput = payment.syp,
            debtUsd = payment.debt,
            createdInvoiceNumber = invoiceNumber,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewInvoiceUiState())

    fun onCustomerSearchChange(query: String) {
        customerSearchQuery.value = query
    }

    fun selectCustomer(customer: CustomerEntity) {
        selectedCustomer.value = customer
    }

    fun selectCategory(categoryId: Long?) {
        selectedCategoryId.value = categoryId
    }

    fun setQty(itemId: Long, qty: Int) {
        cartQuantities.update { it + (itemId to qty.coerceAtLeast(0)) }
    }

    fun incrementQty(itemId: Long) {
        setQty(itemId, (cartQuantities.value[itemId] ?: 0) + 1)
    }

    fun decrementQty(itemId: Long) {
        setQty(itemId, (cartQuantities.value[itemId] ?: 0) - 1)
    }

    fun setPrice(itemId: Long, price: Money) {
        cartPrices.update { it + (itemId to price) }
    }

    fun removeFromCart(itemId: Long) {
        setQty(itemId, 0)
    }

    fun onCashUsdButtonClick() {
        val split = PaymentSplitter.fillFullCashUsd(uiState.value.cartTotal)
        applySplit(split)
    }

    fun onDebtButtonClick() {
        val split = PaymentSplitter.fillFullDebt(uiState.value.cartTotal)
        applySplit(split)
    }

    fun onCashSypButtonClick() {
        val state = uiState.value
        val split = PaymentSplitter.fillFullCashSyp(state.cartTotal, state.conversionRate)
        applySplit(split)
    }

    fun onConversionRateChange(value: String) {
        conversionRateInput.value = value
        recomputeManual()
    }

    fun onCashUsdChange(value: String) {
        cashUsdInput.value = value
        recomputeManual()
    }

    fun onCashSypChange(value: String) {
        cashSypInput.value = value
        recomputeManual()
    }

    private fun recomputeManual() {
        val state = uiState.value
        val split = PaymentSplitter.manualEntry(
            total = state.cartTotal,
            cashUsd = state.cashUsd,
            cashSyp = state.cashSyp,
            conversionRate = state.conversionRate,
        )
        debtUsd.value = split.debtUsd
    }

    private fun applySplit(split: PaymentSplitter.Split) {
        cashUsdInput.value = split.cashUsd.amount.toPlainString()
        cashSypInput.value = split.cashSyp.amount.toPlainString()
        debtUsd.value = split.debtUsd
    }

    fun confirmInvoice() {
        val state = uiState.value
        val customerId = state.selectedCustomer?.id ?: return
        viewModelScope.launch {
            val number = salesRepository.createInvoice(
                customerId = customerId,
                lines = state.cartLines,
                conversionRate = state.conversionRate ?: Money.ZERO,
                paidUsdCash = state.cashUsd,
                paidSypCash = state.cashSyp,
                debtUsd = state.debtUsd,
            )
            createdInvoiceNumber.value = number
        }
    }
}

private data class CartSnapshot(
    val items: List<ItemEntity>,
    val categories: List<CategoryEntity>,
    val selectedCategoryId: Long?,
    val quantities: Map<Long, Int>,
    val prices: Map<Long, Money>,
)

private data class PaymentInputSnapshot(
    val rate: String,
    val usd: String,
    val syp: String,
    val debt: Money,
)
