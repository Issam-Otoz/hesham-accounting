package com.hesham.pos.feature.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val saved: Boolean = false,
)

@HiltViewModel
class CategoryEditViewModel @Inject constructor(
    private val repository: CategoriesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryEditUiState())
    val uiState: StateFlow<CategoryEditUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onImagePicked(path: String) = _uiState.update { it.copy(imagePath = path) }

    fun onSave() {
        val state = _uiState.value
        viewModelScope.launch {
            repository.create(state.name, state.imagePath)
            _uiState.update { it.copy(saved = true) }
        }
    }
}
