package com.hesham.pos.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.dao.ItemDao
import com.hesham.pos.core.database.entities.ItemEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class NotificationsUiState(val lowStockItems: List<ItemEntity> = emptyList())

/**
 * Low-stock alerts stay live-queried (qtyOnHand <= lowStockThreshold) rather than a dismissible
 * list — a notification only disappears once the user either restocks the item (purchase invoice)
 * or edits its threshold, matching the client's request that these not be silently cleared.
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(itemDao: ItemDao) : ViewModel() {

    val uiState: StateFlow<NotificationsUiState> = itemDao.observeLowStock()
        .map { NotificationsUiState(lowStockItems = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsUiState())
}
