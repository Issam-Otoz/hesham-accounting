package com.hesham.pos.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.domain.Money
import com.hesham.pos.navigation.ItemEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ItemEditUiState(
    val code: String = "",
    val name: String = "",
    val partNumber: String = "",
    val categoryId: Long? = null,
    val avgCost: String = "",
    val openingQty: String = "",
    val lowStockThreshold: String = "",
    val price1: String = "",
    val price2: String = "",
    val price3: String = "",
    val imagePath: String? = null,
    val isEditing: Boolean = false,
    val saved: Boolean = false,
    val codeError: Boolean = false,
)

@HiltViewModel
class ItemEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
) : ViewModel() {

    private val itemId: Long? = savedStateHandle.toRoute<ItemEdit>().id

    private val _uiState = MutableStateFlow(ItemEditUiState(isEditing = itemId != null))
    val uiState: StateFlow<ItemEditUiState> = _uiState.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> =
        categoriesRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            if (itemId != null) {
                itemsRepository.getById(itemId)?.let { item ->
                    _uiState.update {
                        it.copy(
                            code = item.code,
                            name = item.name,
                            partNumber = item.partNumber.orEmpty(),
                            categoryId = item.categoryId,
                            avgCost = item.avgCost.amount.toPlainString(),
                            openingQty = item.openingQty.toString(),
                            lowStockThreshold = item.lowStockThreshold.toString(),
                            price1 = item.price1.amount.toPlainString(),
                            price2 = item.price2.amount.toPlainString(),
                            price3 = item.price3.amount.toPlainString(),
                            imagePath = item.imagePath,
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(code = itemsRepository.previewNextCode()) }
            }
        }
    }

    fun onCodeChange(value: String) = _uiState.update { it.copy(code = value, codeError = false) }
    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onPartNumberChange(value: String) = _uiState.update { it.copy(partNumber = value) }
    fun onCategoryChange(id: Long) = _uiState.update { it.copy(categoryId = id) }
    fun onAvgCostChange(value: String) = _uiState.update { it.copy(avgCost = value) }
    fun onOpeningQtyChange(value: String) = _uiState.update { it.copy(openingQty = value) }
    fun onLowStockThresholdChange(value: String) = _uiState.update { it.copy(lowStockThreshold = value) }
    fun onPrice1Change(value: String) = _uiState.update { it.copy(price1 = value) }
    fun onPrice2Change(value: String) = _uiState.update { it.copy(price2 = value) }
    fun onPrice3Change(value: String) = _uiState.update { it.copy(price3 = value) }
    fun onImagePicked(path: String) = _uiState.update { it.copy(imagePath = path) }

    fun onSave() {
        val state = _uiState.value
        val categoryId = state.categoryId ?: return
        viewModelScope.launch {
            if (itemId != null) {
                itemsRepository.getById(itemId)?.let { existing ->
                    itemsRepository.update(
                        item = existing,
                        name = state.name,
                        partNumber = state.partNumber.ifBlank { null },
                        categoryId = categoryId,
                        avgCost = state.avgCost.toMoney(),
                        openingQty = state.openingQty.toIntOrNull() ?: existing.openingQty,
                        lowStockThreshold = state.lowStockThreshold.toIntOrNull() ?: 0,
                        price1 = state.price1.toMoney(),
                        price2 = state.price2.toMoney(),
                        price3 = state.price3.toMoney(),
                        imagePath = state.imagePath,
                    )
                }
            } else {
                if (state.code.isBlank() || itemsRepository.isCodeTaken(state.code)) {
                    _uiState.update { it.copy(codeError = true) }
                    return@launch
                }
                itemsRepository.create(
                    code = state.code,
                    name = state.name,
                    partNumber = state.partNumber.ifBlank { null },
                    categoryId = categoryId,
                    avgCost = state.avgCost.toMoney(),
                    openingQty = state.openingQty.toIntOrNull() ?: 0,
                    lowStockThreshold = state.lowStockThreshold.toIntOrNull() ?: 0,
                    price1 = state.price1.toMoney(),
                    price2 = state.price2.toMoney(),
                    price3 = state.price3.toMoney(),
                    imagePath = state.imagePath,
                )
            }
            _uiState.update { it.copy(saved = true) }
        }
    }

    private fun String.toMoney(): Money = Money.of(ifBlank { "0" })
}
