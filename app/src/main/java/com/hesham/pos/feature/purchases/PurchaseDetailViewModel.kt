package com.hesham.pos.feature.purchases

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.navigation.PurchaseDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PurchaseDetailUiState(
    val detail: PurchaseLineDetail? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class PurchaseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val purchasesRepository: PurchasesRepository,
) : ViewModel() {

    private val lineId: Long = savedStateHandle.toRoute<PurchaseDetail>().lineId

    private val _uiState = MutableStateFlow(PurchaseDetailUiState())
    val uiState: StateFlow<PurchaseDetailUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    private fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(detail = purchasesRepository.getLineDetail(lineId)) }
        }
    }

    fun onDelete() {
        viewModelScope.launch {
            if (purchasesRepository.deletePurchase(lineId)) {
                _uiState.update { it.copy(deleted = true) }
            }
        }
    }
}
