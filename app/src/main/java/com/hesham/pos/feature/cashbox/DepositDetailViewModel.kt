package com.hesham.pos.feature.cashbox

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.DepositEntity
import com.hesham.pos.navigation.DepositDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DepositDetailUiState(
    val deposit: DepositEntity? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class DepositDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cashBoxRepository: CashBoxRepository,
) : ViewModel() {

    private val depositId: Long = savedStateHandle.toRoute<DepositDetail>().depositId
    private val deleted = MutableStateFlow(false)

    /** Observes (not a one-shot fetch) so an edit made via تعديل refreshes this screen on return. */
    val uiState: StateFlow<DepositDetailUiState> = combine(
        cashBoxRepository.observeDepositById(depositId),
        deleted,
    ) { deposit, isDeleted -> DepositDetailUiState(deposit, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DepositDetailUiState())

    fun onDelete() {
        val deposit = uiState.value.deposit ?: return
        viewModelScope.launch {
            cashBoxRepository.deleteDeposit(deposit)
            deleted.value = true
        }
    }
}
