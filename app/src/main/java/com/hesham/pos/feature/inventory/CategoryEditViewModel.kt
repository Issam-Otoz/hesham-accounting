package com.hesham.pos.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.navigation.CategoryEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryEditUiState(
    val name: String = "",
    val imagePath: String? = null,
    val isEditing: Boolean = false,
    val saved: Boolean = false,
)

@HiltViewModel
class CategoryEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CategoriesRepository,
) : ViewModel() {

    private val categoryId: Long? = savedStateHandle.toRoute<CategoryEdit>().id

    private val _uiState = MutableStateFlow(CategoryEditUiState(isEditing = categoryId != null))
    val uiState: StateFlow<CategoryEditUiState> = _uiState.asStateFlow()

    init {
        if (categoryId != null) {
            viewModelScope.launch {
                repository.getById(categoryId)?.let { category ->
                    _uiState.update { it.copy(name = category.name, imagePath = category.imagePath) }
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onImagePicked(path: String) = _uiState.update { it.copy(imagePath = path) }

    fun onSave() {
        val state = _uiState.value
        viewModelScope.launch {
            val id = categoryId
            if (id != null) {
                repository.update(id, state.name, state.imagePath)
            } else {
                repository.create(state.name, state.imagePath)
            }
            _uiState.update { it.copy(saved = true) }
        }
    }
}
