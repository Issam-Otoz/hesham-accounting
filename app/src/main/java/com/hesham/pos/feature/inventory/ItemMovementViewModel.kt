package com.hesham.pos.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.navigation.ItemMovement
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ItemMovementUiState(
    val item: ItemEntity? = null,
    val entries: List<MovementEntry> = emptyList(),
)

@HiltViewModel
class ItemMovementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: ItemsRepository,
) : ViewModel() {

    private val itemId: Long = savedStateHandle.toRoute<ItemMovement>().itemId
    private val item = MutableStateFlow<ItemEntity?>(null)

    val uiState: StateFlow<ItemMovementUiState> = combine(
        item,
        repository.observeMovement(itemId),
    ) { i, entries -> ItemMovementUiState(i, entries) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemMovementUiState())

    init {
        viewModelScope.launch {
            item.value = repository.getById(itemId)
        }
    }
}
