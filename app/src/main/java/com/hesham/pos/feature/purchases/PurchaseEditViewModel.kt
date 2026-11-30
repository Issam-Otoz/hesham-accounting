package com.hesham.pos.feature.purchases

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.domain.Money
import com.hesham.pos.navigation.PurchaseEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PurchaseEditUiState(
    val lineId: Long = 0,
    val itemName: String = "",
    val itemCode: String = "",
    val priceInput: String = "",
    val qtyInput: String = "",
    val date: Instant = Instant.now(),
    val isLatest: Boolean = true,
    val saved: Boolean = false,
) {
    val unitCost: Money get() = priceInput.toMoneyOrNull() ?: Money.ZERO
    val qty: Int get() = qtyInput.toIntOrNull() ?: 0
    val canConfirm: Boolean get() = isLatest && qty > 0 && unitCost > Money.ZERO
}

private fun String.toMoneyOrNull(): Money? = toBigDecimalOrNull()?.let { Money(it) }
private fun String.toBigDecimalOrNull(): BigDecimal? = if (isBlank()) null else runCatching { BigDecimal(this) }.getOrNull()

@HiltViewModel
class PurchaseEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val purchasesRepository: PurchasesRepository,
) : ViewModel() {

    private val lineId: Long = savedStateHandle.toRoute<PurchaseEdit>().lineId

    private val _uiState = MutableStateFlow(PurchaseEditUiState())
    val uiState: StateFlow<PurchaseEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val detail = purchasesRepository.getLineDetail(lineId) ?: return@launch
            _uiState.value = PurchaseEditUiState(
                lineId = lineId,
                itemName = detail.item.name,
                itemCode = detail.item.code,
                priceInput = detail.line.unitCost.amount.toPlainString(),
                qtyInput = detail.line.qty.toString(),
                date = detail.invoice.date,
                isLatest = detail.isLatest,
            )
        }
    }

    fun onPriceChange(value: String) = _uiState.update { it.copy(priceInput = value) }
    fun onQtyChange(value: String) = _uiState.update { it.copy(qtyInput = value) }
    fun onDateChange(value: Instant) = _uiState.update { it.copy(date = value) }

    fun onSave() {
        val state = _uiState.value
        if (!state.canConfirm) return
        viewModelScope.launch {
            if (purchasesRepository.updatePurchase(state.lineId, state.qty, state.unitCost, state.date)) {
                _uiState.update { it.copy(saved = true) }
            }
        }
    }
}
