package com.hesham.pos.feature.purchases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.domain.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NewPurchaseUiState(
    val codeInput: String = "",
    val matchedItem: ItemEntity? = null,
    val suggestions: List<ItemEntity> = emptyList(),
    val priceInput: String = "",
    val qtyInput: String = "",
    val date: Instant = Instant.now(),
    val createdPurchaseNumber: String? = null,
) {
    val unitCost: Money get() = priceInput.toMoneyOrNull() ?: Money.ZERO
    val qty: Int get() = qtyInput.toIntOrNull() ?: 0
    val canConfirm: Boolean get() = matchedItem != null && qty > 0 && unitCost > Money.ZERO
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class NewPurchaseViewModel @Inject constructor(
    private val purchasesRepository: PurchasesRepository,
) : ViewModel() {

    private val codeInput = MutableStateFlow("")
    private val matchedItem = MutableStateFlow<ItemEntity?>(null)
    private val priceInput = MutableStateFlow("")
    private val qtyInput = MutableStateFlow("")
    private val date = MutableStateFlow(Instant.now())
    private val createdPurchaseNumber = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val suggestions = combine(codeInput, matchedItem) { code, item -> code to item }
        .flatMapLatest { (code, item) ->
            if (item != null || code.isBlank()) flowOf(emptyList()) else purchasesRepository.searchItems(code)
        }

    private val codeState = combine(codeInput, matchedItem, suggestions) { code, item, suggestions -> Triple(code, item, suggestions) }
    private val entryState = combine(priceInput, qtyInput, date) { price, qty, d -> Triple(price, qty, d) }

    val uiState: StateFlow<NewPurchaseUiState> = combine(codeState, entryState, createdPurchaseNumber) { code, entry, number ->
        NewPurchaseUiState(
            codeInput = code.first,
            matchedItem = code.second,
            suggestions = code.third,
            priceInput = entry.first,
            qtyInput = entry.second,
            date = entry.third,
            createdPurchaseNumber = number,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewPurchaseUiState())

    /** Designer note (node 1:731): entering the item code autofills the item name; otherwise shows live suggestions. */
    fun onCodeChange(value: String) {
        codeInput.value = value
        matchedItem.value = null
        viewModelScope.launch {
            val exact = if (value.isBlank()) null else purchasesRepository.getItemByCode(value)
            if (exact != null) matchedItem.value = exact
        }
    }

    fun onSuggestionSelected(item: ItemEntity) {
        codeInput.value = item.code
        matchedItem.value = item
    }

    fun onPriceChange(value: String) {
        priceInput.value = value
    }

    fun onQtyChange(value: String) {
        qtyInput.value = value
    }

    fun onDateChange(value: Instant) {
        date.value = value
    }

    fun confirmPurchase() {
        val state = uiState.value
        val item = state.matchedItem ?: return
        if (!state.canConfirm) return
        viewModelScope.launch {
            val number = purchasesRepository.createPurchase(item.id, state.qty, state.unitCost, state.date)
            createdPurchaseNumber.value = number
        }
    }
}
