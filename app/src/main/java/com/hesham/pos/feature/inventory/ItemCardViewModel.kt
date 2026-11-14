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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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

    private val deleted = MutableStateFlow(false)

    /** Observes (not a one-shot fetch) so edits made elsewhere refresh this screen on return. */
    val uiState: StateFlow<ItemCardUiState> = combine(
        repository.observeById(itemId),
        deleted,
    ) { item, isDeleted -> ItemCardUiState(item, isDeleted) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemCardUiState())

    fun onDelete() {
        val item = uiState.value.item ?: return
        viewModelScope.launch {
            repository.delete(item)
            deleted.value = true
        }
    }
}
