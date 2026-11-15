package com.hesham.pos.feature.receipts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.navigation.ReceiptDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReceiptDetailUiState(
    val receipt: ReceiptEntity? = null,
    val customer: CustomerEntity? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class ReceiptDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val receiptsRepository: ReceiptsRepository,
    private val customersRepository: CustomersRepository,
) : ViewModel() {

    private val receiptId: Long = savedStateHandle.toRoute<ReceiptDetail>().receiptId

    private val customer = MutableStateFlow<CustomerEntity?>(null)
    private val deleted = MutableStateFlow(false)

    /** Observes (not a one-shot fetch) so an edit made via تعديل refreshes this screen on return. */
    val uiState: StateFlow<ReceiptDetailUiState> = combine(
        receiptsRepository.observeById(receiptId),
        customer,
        deleted,
    ) { receipt, c, isDeleted -> ReceiptDetailUiState(receipt, c, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReceiptDetailUiState())

    init {
        viewModelScope.launch {
            val receipt = receiptsRepository.getById(receiptId) ?: return@launch
            customer.value = customersRepository.getById(receipt.customerId)
        }
    }

    fun onDelete() {
        val receipt = uiState.value.receipt ?: return
        viewModelScope.launch {
            receiptsRepository.deleteReceipt(receipt)
            deleted.value = true
        }
    }
}
