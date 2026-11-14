package com.hesham.pos.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CustomerEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val PAGE_SIZE = 100

data class CustomerListUiState(
    val query: String = "",
    val page: Int = 0,
    val pageRows: List<CustomerEntity> = emptyList(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val rangeLabel: String = "0 - 0",
)

@HiltViewModel
class CustomerListViewModel @Inject constructor(
    private val repository: CustomersRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val page = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<CustomerListUiState> = combine(
        query,
        page,
        query.flatMapLatest { repository.observe(it) },
    ) { currentQuery, currentPage, allRows ->
        val start = currentPage * PAGE_SIZE
        val pageRows = allRows.drop(start).take(PAGE_SIZE)
        CustomerListUiState(
            query = currentQuery,
            page = currentPage,
            pageRows = pageRows,
            hasPrevious = currentPage > 0,
            hasNext = start + PAGE_SIZE < allRows.size,
            rangeLabel = if (allRows.isEmpty()) "0 - 0" else "${start + 1} - ${start + pageRows.size}",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerListUiState())

    fun onQueryChange(value: String) {
        query.value = value
        page.value = 0
    }

    fun onNextPage() {
        page.update { it + 1 }
    }

    fun onPreviousPage() {
        page.update { (it - 1).coerceAtLeast(0) }
    }
}
