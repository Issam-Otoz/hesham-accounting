package com.hesham.pos.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.navigation.ItemCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ItemCardUiState(
    val item: ItemEntity? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class ItemCardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ItemsRepository,
) : ViewModel() {

    private val itemId: Long = savedStateHandle.toRoute<ItemCard>().id

    private val _uiState = MutableStateFlow(ItemCardUiState())
    val uiState: StateFlow<ItemCardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = ItemCardUiState(item = repository.getById(itemId))
        }
    }

    fun onDelete() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            repository.delete(item)
            _uiState.value = _uiState.value.copy(deleted = true)
        }
    }
}
