package com.hesham.pos.feature.sales

import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.formatSyp
import com.hesham.pos.core.domain.toSyp
import com.hesham.pos.core.domain.PaymentCurrency
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.BalanceCalculator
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
import kotlinx.coroutines.flow.flowOf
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
    val cartQtyInputs: Map<Long, String> = emptyMap(),
    val cartPriceInputs: Map<Long, String> = emptyMap(),
    val lastPricesByItemId: Map<Long, Money> = emptyMap(),
    val conversionRateInput: String = "",
    val cashUsdInput: String = "",
    /** Client: the "نقد سوري" field is typed in DOLLARS — how much of the invoice the customer
     * settles in Syrian pounds — and the app works out the pounds to collect ([cashSyp]). */
    val cashSypUsdInput: String = "",
    val discountInput: String = "",
    val debtUsd: Money = Money.ZERO,
    /** Set only while editing an invoice: its stored SYP amount, reused verbatim for as long as
     * the SYP field and the rate are left untouched (see [cashSyp]). */
    val preloadedSyp: PreloadedSyp? = null,
    val createdInvoiceNumber: String? = null,
    val savedEdit: Boolean = false,
    /** Set only while editing an existing invoice — its own old debt effect, still baked into
     * [selectedCustomer]'s live balance until save, must be backed out of the preview below. */
    val originalInvoiceDebtUsd: Money? = null,
    /** null until chosen on the screen that opens a new invoice; an edited invoice keeps its own. */
    val currency: PaymentCurrency? = null,
    /** Rate typed on that opening screen — the SYP-mode fallback if the payment-screen rate
     * field is cleared, so prices never become undefined mid-invoice. */
    val chosenRateInput: String = "",
) {
    val isSypMode: Boolean get() = currency == PaymentCurrency.SYP

    /**
     * Rate used to show/enter pounds in SYP mode: the payment screen's (editable) rate, or the
     * one chosen at the start if that field is cleared. Null in dollar mode.
     */
    val sypRate: Money?
        get() {
            if (!isSypMode) return null
            return conversionRate?.takeIf { it > Money.ZERO }
                ?: chosenRateInput.toMoneyOrNull()?.takeIf { it > Money.ZERO }
        }

    /** [selectedCustomer]'s balance with this in-progress edit's own old debt effect reversed out
     * first — otherwise the "balance after invoice" preview would double-count it while editing
     * (the customer's stored balance still includes the pre-edit debt until the edit is saved). */
    val previousBalance: Money
        get() {
            val balance = selectedCustomer?.balance ?: return Money.ZERO
            val originalDebt = originalInvoiceDebtUsd ?: return balance
            return BalanceCalculator.afterReceipt(balance, originalDebt)
        }

    val itemsInSelectedCategory: List<ItemEntity>
        get() = if (selectedCategoryId == null) allItems else allItems.filter { it.categoryId == selectedCategoryId }

    /** Qty text as typed — kept as a raw string (not round-tripped through Int) so manual editing
     * doesn't fight the display, e.g. clearing the field to type a new value no longer snaps back
     * to "0" mid-edit (client feedback). */
    fun qtyInputFor(itemId: Long): String = cartQtyInputs[itemId] ?: "0"
    fun qtyFor(itemId: Long): Int = cartQtyInputs[itemId]?.toIntOrNull() ?: 0

    /** Price text as typed — same raw-string rationale as [qtyInputFor] (client feedback: the price
     * field appeared to go blank while editing because every keystroke was immediately reformatted). */
    /**
     * Prices are always typed in DOLLARS, in both modes (client: "بحط الاسعار بالدولار بالفاتورة
     * وبعدل للسعر بالفاتورة بالدولار بس تحت كل قطعة بيعطيني شو بيعادلها بالسوري") — SYP mode only
     * adds the pounds equivalent under each item ([sypEquivalentFor]).
     */
    fun priceInputFor(item: ItemEntity): String =
        // stripTrailingZeros: a remembered last price can carry storage scale ("10.000000").
        cartPriceInputs[item.id] ?: defaultPriceFor(item).amount.stripTrailingZeros().toPlainString()

    /** Unit price in dollars — what is stored. */
    fun priceFor(item: ItemEntity): Money = cartPriceInputs[item.id]?.toMoneyOrNull() ?: defaultPriceFor(item)

    /** SYP mode: "يعادل سوري" under an item — its dollar unit price at the invoice rate; null in dollar mode. */
    fun sypEquivalentFor(item: ItemEntity): String? {
        val rate = sypRate ?: return null
        return priceFor(item).toSyp(rate).formatSyp()
    }

    /** A cart line's unit price as entered (dollars). */
    fun displayUnitPrice(line: CartLine): String = line.unitPrice.formatUsd()

    val cartLines: List<CartLine>
        get() = allItems.mapNotNull { item ->
            val qty = qtyFor(item.id)
            if (qty <= 0) return@mapNotNull null
            CartLine(item, qty, priceFor(item))
        }

    // Client: "عند الضغط على عدد القطع... يحذف القطعة بدل امكانية التعديل عليها" — tapping the qty
    // field to retype it clears the text to blank first (QuantityStepper's focus-clear UX), which
    // parses to 0; if the cart review screen's row list used [cartLines] (qty>0 only) directly, the
    // whole row vanished the instant the field gained focus, before the user could type anything.
    // This mirrors every item that was explicitly added (has a qty-input entry at all) regardless of
    // its current in-progress text, so only the explicit remove (✕) button — which deletes the entry
    // outright, see [NewInvoiceViewModel.removeFromCart] — actually removes the row.
    val cartReviewLines: List<CartLine>
        get() = allItems.filter { cartQtyInputs.containsKey(it.id) }.map { CartLine(it, qtyFor(it.id), priceFor(it)) }

    val cartTotal: Money get() = cartLines.fold(Money.ZERO) { acc, line -> acc + line.lineTotal }

    /** SYP mode: the dollar total at the invoice rate, in whole pounds — the same figure the
     * invoice detail/printout shows as its total. */
    val cartTotalSyp: Money
        get() {
            val rate = sypRate ?: return Money.ZERO
            return cartTotal.toSyp(rate)
        }

    /** The cart total as entered (dollars). */
    val displayCartTotal: String get() = cartTotal.formatUsd()

    /** SYP mode: the cart total's pounds equivalent, shown under it; null in dollar mode. */
    val cartTotalSypEquivalent: String? get() = if (sypRate != null) cartTotalSyp.formatSyp() else null

    // Client: "اضافة زر خصم عند الدفع بفاتورة المبيعات... قادر على قراءة الفواصل مثل نصف دولار" — a
    // fixed-amount discount (decimals allowed) subtracted from the cart total before it's split
    // between cash/debt. [SalesInvoiceEntity.totalUsd] stays the gross line-items sum; this is the
    // amount actually owed/payable.
    // In SYP mode the discount is typed in pounds ([discountSyp]) and stored as dollars.
    val discount: Money
        get() {
            val typed = discountInput.toMoneyOrNull() ?: return Money.ZERO
            val rate = sypRate
            return if (rate != null) typed / rate else typed
        }
    val payableTotal: Money get() = (cartTotal - discount).coerceAtLeast(Money.ZERO)

    val discountSyp: Money get() = if (sypRate != null) discountInput.toMoneyOrNull() ?: Money.ZERO else Money.ZERO
    val payableSyp: Money get() = (cartTotalSyp - discountSyp).coerceAtLeast(Money.ZERO)

    /** SYP mode: pounds still owed — the debt figure the customer sees. */
    val debtSyp: Money get() = payableSyp - cashSyp

    val conversionRate: Money? get() = conversionRateInput.toMoneyOrNull()
    /** Always zero in SYP mode — there is no dollar-cash field there. */
    val cashUsd: Money get() = if (isSypMode) Money.ZERO else cashUsdInput.toMoneyOrNull() ?: Money.ZERO

    /** Dollar value of the part paid in Syrian pounds. In dollar mode that is exactly what is
     * typed; in SYP mode the field holds pounds, so it is those pounds at the rate. */
    val cashSypUsdValue: Money
        get() {
            val typed = cashSypUsdInput.toMoneyOrNull() ?: return Money.ZERO
            if (!isSypMode) return typed
            val rate = sypRate ?: return Money.ZERO
            return typed / rate
        }

    /**
     * The Syrian pounds actually collected — what gets stored on the invoice and printed, still in
     * pounds (client: "بالفاتورة بيكتب النقد سوري بالسوري بيضل مثل ما هو"). Zero until a rate exists.
     * An invoice opened for editing keeps its stored pound amount untouched while this field and
     * the rate are unchanged: re-deriving it from a rounded dollar figure would silently drift an
     * invoice the user never touched (7,000,000 SYP ÷ 15,525 × 15,525 ≠ 7,000,000 once rounded).
     */
    val cashSyp: Money
        get() {
            // SYP mode: the field already holds pounds.
            if (isSypMode) return cashSypUsdInput.toMoneyOrNull() ?: Money.ZERO
            val rate = conversionRate
            if (rate == null || !PaymentSplitter.isSypEditable(rate)) return Money.ZERO
            preloadedSyp?.let { if (it.usdInput == cashSypUsdInput && it.rateInput == conversionRateInput) return it.syp }
            return cashSypUsdValue * rate.amount
        }
    val isSypEditable: Boolean get() = if (isSypMode) sypRate != null else PaymentSplitter.isSypEditable(conversionRate)

    /** "Balance after invoice" preview: previous balance + the whole invoice, constant whatever
     * the cash/debt split (client), in the document's currency. */
    val displayBalanceAfter: Money
        get() {
            val usd = BalanceCalculator.afterInvoice(previousBalance, payableTotal)
            val rate = sypRate ?: return usd
            return previousBalance.toSyp(rate) + payableSyp
        }

    fun formatAmount(amount: Money): String = if (sypRate != null) amount.formatSyp() else amount.formatUsd()

    /** A dollar amount (e.g. the customer's balance) as this document shows it. */
    fun formatUsdAmount(amount: Money): String {
        val rate = sypRate ?: return amount.formatUsd()
        return amount.toSyp(rate).formatSyp()
    }

    // Client: "اذا الزبون اخد قطعة معينة قبل بمرة ينزل تلقائي اخر سعر انحسبله" — the last price
    // actually charged to this customer for this item wins over the price-tier default.
    fun defaultPriceFor(item: ItemEntity): Money = lastPricesByItemId[item.id] ?: when (selectedCustomer?.priceLevel) {
        2 -> item.price2
        3 -> item.price3
        else -> item.price1
    }
}

/** See [NewInvoiceUiState.cashSyp]. */
data class PreloadedSyp(val usdInput: String, val rateInput: String, val syp: Money)

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

/**
 * Shared by both the new-invoice wizard (no [invoiceId]) and "تعديل" invoice editing ([invoiceId]
 * set) — client: editing a sales invoice must let the items/qty/price be edited too, not just the
 * payment split, so this reuses the exact same items→cart→payment screens and cart-editing state
 * for both, differing only in how [confirmInvoice] persists and how it's pre-seeded in [init].
 */
@HiltViewModel
class NewInvoiceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
    private val salesRepository: SalesRepository,
) : ViewModel() {

    private val invoiceId: Long? = savedStateHandle.get<Long>("invoiceId")

    private val customerSearchQuery = MutableStateFlow("")
    private val selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val cartQtyInputs = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val cartPriceInputs = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val conversionRateInput = MutableStateFlow("")
    private val cashUsdInput = MutableStateFlow("")
    private val cashSypUsdInput = MutableStateFlow("")
    private val preloadedSyp = MutableStateFlow<PreloadedSyp?>(null)
    private val discountInput = MutableStateFlow("")
    private val currency = MutableStateFlow<PaymentCurrency?>(null)
    private val chosenRateInput = MutableStateFlow("")
    // There is deliberately no stored "debt" state: debt is always derived in [uiState] as
    // payable total − dollar cash − dollar value paid in pounds. It used to be a separate flow
    // written by each input handler from `uiState.value` — but that value is produced
    // asynchronously, so the handler read the state from BEFORE the keystroke it was handling and
    // the debt on screen (and saved) could lag one keystroke behind (385 − 1.25 showing 383.8).
    // Deriving it also keeps it right when the cart or the discount changes after a payment
    // choice, and means an untouched invoice is all debt without any special-casing.
    private val createdInvoiceNumber = MutableStateFlow<String?>(null)
    private val savedEdit = MutableStateFlow(false)
    private val originalInvoiceDebtUsd = MutableStateFlow<Money?>(null)

    init {
        val editingId = invoiceId
        if (editingId != null) {
            viewModelScope.launch {
                val invoice = salesRepository.getById(editingId) ?: return@launch
                val lines = salesRepository.linesForInvoice(editingId)
                selectedCustomer.value = customersRepository.getById(invoice.customerId)
                cartQtyInputs.value = lines.associate { it.itemId to "${it.qty}" }
                val rateText = invoice.conversionRate.amount.toPlainString()
                conversionRateInput.value = rateText
                currency.value = invoice.currency
                if (invoice.currency == PaymentCurrency.SYP && invoice.conversionRate > Money.ZERO) {
                    // A pounds invoice: prices are still edited in dollars, payment in pounds.
                    val rate = invoice.conversionRate
                    chosenRateInput.value = rateText
                    cartPriceInputs.value = lines.associate { it.itemId to it.unitPriceUsd.amount.stripTrailingZeros().toPlainString() }
                    cashSypUsdInput.value = invoice.paidSypCash.takeIf { it > Money.ZERO }?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()
                    discountInput.value = invoice.discountUsd.takeIf { it > Money.ZERO }?.toSyp(rate)?.amount?.toPlainString().orEmpty()
                    originalInvoiceDebtUsd.value = invoice.debtUsd
                    return@launch
                }
                cartPriceInputs.value = lines.associate { it.itemId to it.unitPriceUsd.amount.toPlainString() }
                cashUsdInput.value = invoice.paidUsdCash.amount.toPlainString()
                // The field is in dollars now, the stored amount is in pounds: show its dollar
                // value, and remember the exact pounds so an untouched edit saves them unchanged.
                val sypUsdText = if (PaymentSplitter.isSypEditable(invoice.conversionRate) && invoice.paidSypCash > Money.ZERO) {
                    (invoice.paidSypCash / invoice.conversionRate).amount.stripTrailingZeros().toPlainString()
                } else {
                    ""
                }
                cashSypUsdInput.value = sypUsdText
                preloadedSyp.value = PreloadedSyp(usdInput = sypUsdText, rateInput = rateText, syp = invoice.paidSypCash)
                discountInput.value = invoice.discountUsd.amount.toPlainString()
                originalInvoiceDebtUsd.value = invoice.debtUsd
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val customerResults = customerSearchQuery.flatMapLatest { customersRepository.observe(it) }

    private val allItems = itemsRepository.observe("")
    private val categories = categoriesRepository.observeAll()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lastPricesByItemId = selectedCustomer.flatMapLatest { customer ->
        if (customer == null) flowOf(emptyMap()) else salesRepository.observeLastPrices(customer.id)
    }

    private val pickCustomerState = combine(customerSearchQuery, customerResults, selectedCustomer) { query, results, selected ->
        Triple(query, results, selected)
    }

    private val cartBase = combine(allItems, categories, selectedCategoryId, cartQtyInputs, cartPriceInputs) {
            items, cats, categoryId, quantities, prices ->
        CartSnapshot(items, cats, categoryId, quantities, prices)
    }

    private val cartState = combine(cartBase, lastPricesByItemId) { base, lastPrices ->
        base.copy(lastPricesByItemId = lastPrices)
    }

    private val paymentBase = combine(
        conversionRateInput,
        cashUsdInput,
        cashSypUsdInput,
        discountInput,
        originalInvoiceDebtUsd,
    ) { rate, usd, sypUsd, discount, originalDebt -> PaymentInputSnapshot(rate, usd, sypUsd, discount, originalDebt) }

    private val paymentState = combine(paymentBase, preloadedSyp, currency, chosenRateInput) { base, preloaded, cur, chosenRate ->
        base.copy(preloadedSyp = preloaded, currency = cur, chosenRateInput = chosenRate)
    }

    val uiState: StateFlow<NewInvoiceUiState> = combine(
        pickCustomerState,
        cartState,
        paymentState,
        createdInvoiceNumber,
        savedEdit,
    ) { pickCustomer, cart, payment, invoiceNumber, edited ->
        val state = NewInvoiceUiState(
            customerSearchQuery = pickCustomer.first,
            customerResults = pickCustomer.second,
            selectedCustomer = pickCustomer.third,
            categories = cart.categories,
            selectedCategoryId = cart.selectedCategoryId,
            allItems = cart.items,
            cartQtyInputs = cart.quantities,
            cartPriceInputs = cart.prices,
            lastPricesByItemId = cart.lastPricesByItemId,
            conversionRateInput = payment.rate,
            cashUsdInput = payment.usd,
            cashSypUsdInput = payment.sypUsd,
            discountInput = payment.discountInput,
            preloadedSyp = payment.preloadedSyp,
            currency = payment.currency,
            chosenRateInput = payment.chosenRateInput,
            createdInvoiceNumber = invoiceNumber,
            savedEdit = edited,
            originalInvoiceDebtUsd = payment.originalDebt,
        )
        if (state.isSypMode) {
            // Straight from the pounds still owed, so paying exactly the pounds total leaves a
            // debt of exactly zero (converting each part separately could leave 0.000001).
            val rate = state.sypRate
            return@combine state.copy(debtUsd = if (rate != null) state.debtSyp / rate else state.payableTotal)
        }
        state.copy(
            debtUsd = PaymentSplitter.manualEntryUsdValue(
                total = state.payableTotal,
                cashUsd = state.cashUsd,
                cashSypUsdValue = state.cashSypUsdValue,
                conversionRate = state.conversionRate,
            ).debtUsd,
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
        cartQtyInputs.update { it + (itemId to qty.coerceAtLeast(0).toString()) }
    }

    /** Raw manual edit of the qty text field — not clamped/parsed here, so typing (e.g. clearing
     * the field to enter a new value) isn't fought by an immediate round-trip reformat. */
    fun onQtyInputChange(itemId: Long, value: String) {
        cartQtyInputs.update { it + (itemId to value) }
    }

    fun incrementQty(itemId: Long) {
        setQty(itemId, (cartQtyInputs.value[itemId]?.toIntOrNull() ?: 0) + 1)
    }

    fun decrementQty(itemId: Long) {
        setQty(itemId, (cartQtyInputs.value[itemId]?.toIntOrNull() ?: 0) - 1)
    }

    /** Raw manual edit of the price text field — same rationale as [onQtyInputChange]. */
    fun onPriceInputChange(itemId: Long, value: String) {
        cartPriceInputs.update { it + (itemId to value) }
    }

    /** Explicit removal (✕ button) deletes the entry outright, unlike merely zeroing a qty text,
     * so the cart review screen's row list ([NewInvoiceUiState.cartReviewLines]) actually drops it. */
    fun removeFromCart(itemId: Long) {
        cartQtyInputs.update { it - itemId }
        cartPriceInputs.update { it - itemId }
    }

    /**
     * The screen that opens a new invoice: dollars, or Syrian pounds at [rateInput] (required —
     * the pounds button does nothing without a valid rate, client: "ما فيني اكبس سوري لحتى علي
     * تحويل العملة"). Returns whether the choice was accepted.
     */
    fun chooseCurrency(choice: PaymentCurrency, rateInput: String): Boolean {
        if (choice == PaymentCurrency.SYP && !PaymentSplitter.isSypEditable(rateInput.toMoneyOrNull())) return false
        currency.value = choice
        chosenRateInput.value = if (choice == PaymentCurrency.SYP) rateInput else ""
        // The payment screen's rate starts as the one chosen here, still editable there.
        if (choice == PaymentCurrency.SYP) conversionRateInput.value = rateInput
        return true
    }

    /** Whole invoice paid in dollar cash. */
    fun onCashUsdButtonClick() {
        cashUsdInput.value = uiState.value.payableTotal.amount.toPlainString()
        cashSypUsdInput.value = ""
    }

    /** Whole invoice on credit: nothing paid, so the derived debt is the full total. */
    fun onDebtButtonClick() {
        cashUsdInput.value = ""
        cashSypUsdInput.value = ""
    }

    /** Whole invoice paid in Syrian pounds: the (dollar-denominated) SYP field gets the full
     * total. Does nothing until a rate is entered — the field is locked then. */
    fun onCashSypButtonClick() {
        val state = uiState.value
        if (!state.isSypEditable) return
        cashUsdInput.value = ""
        cashSypUsdInput.value = if (state.isSypMode) {
            state.payableSyp.amount.toPlainString()
        } else {
            state.payableTotal.amount.toPlainString()
        }
    }

    fun onConversionRateChange(value: String) {
        conversionRateInput.value = value
    }

    fun onCashUsdChange(value: String) {
        cashUsdInput.value = value
    }

    fun onCashSypUsdChange(value: String) {
        cashSypUsdInput.value = value
    }

    fun onDiscountChange(value: String) {
        discountInput.value = value
    }

    fun confirmInvoice() {
        val state = uiState.value
        val editingId = invoiceId
        if (editingId != null) {
            viewModelScope.launch {
                val ok = salesRepository.updateInvoiceWithLines(
                    invoiceId = editingId,
                    lines = state.cartLines,
                    conversionRate = state.sypRate ?: state.conversionRate ?: Money.ZERO,
                    paidUsdCash = state.cashUsd,
                    paidSypCash = state.cashSyp,
                    debtUsd = state.debtUsd,
                    discountUsd = state.discount,
                    currency = state.currency ?: PaymentCurrency.USD,
                )
                if (ok) savedEdit.value = true
            }
            return
        }
        val customerId = state.selectedCustomer?.id ?: return
        viewModelScope.launch {
            val number = salesRepository.createInvoice(
                customerId = customerId,
                lines = state.cartLines,
                conversionRate = state.sypRate ?: state.conversionRate ?: Money.ZERO,
                paidUsdCash = state.cashUsd,
                paidSypCash = state.cashSyp,
                debtUsd = state.debtUsd,
                discountUsd = state.discount,
                currency = state.currency ?: PaymentCurrency.USD,
            )
            createdInvoiceNumber.value = number
        }
    }
}

private data class CartSnapshot(
    val items: List<ItemEntity>,
    val categories: List<CategoryEntity>,
    val selectedCategoryId: Long?,
    val quantities: Map<Long, String>,
    val prices: Map<Long, String>,
    val lastPricesByItemId: Map<Long, Money> = emptyMap(),
)

private data class PaymentInputSnapshot(
    val rate: String,
    val usd: String,
    val sypUsd: String,
    val discountInput: String,
    val originalDebt: Money?,
    val preloadedSyp: PreloadedSyp? = null,
    val currency: PaymentCurrency? = null,
    val chosenRateInput: String = "",
)
