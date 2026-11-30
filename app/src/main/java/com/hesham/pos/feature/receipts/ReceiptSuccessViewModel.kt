package com.hesham.pos.feature.receipts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.database.entities.fullPhoneNumber
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.navigation.ReceiptSuccess
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Looks the receipt back up by its number (this screen is only ever given the number, not the id) so طباعة/حفظ/إرسال can print it. */
data class ReceiptSuccessUiState(
    val receipt: ReceiptEntity? = null,
    val customerName: String = "",
    val customerPhone: String? = null,
)

@HiltViewModel
class ReceiptSuccessViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val receiptsRepository: ReceiptsRepository,
    private val customersRepository: CustomersRepository,
) : ViewModel() {

    private val receiptNumber: String = savedStateHandle.toRoute<ReceiptSuccess>().receiptNumber

    private val _uiState = MutableStateFlow(ReceiptSuccessUiState())
    val uiState: StateFlow<ReceiptSuccessUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val receipt = receiptsRepository.getByNumber(receiptNumber) ?: return@launch
            val customer = customersRepository.getById(receipt.customerId)
            _uiState.value = ReceiptSuccessUiState(receipt, customer?.name.orEmpty(), customer?.fullPhoneNumber())
        }
    }
}
