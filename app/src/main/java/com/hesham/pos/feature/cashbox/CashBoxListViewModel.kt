package com.hesham.pos.feature.cashbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

data class CashBoxListUiState(
    val query: String = "",
    val page: Int = 0,
    /** Full filtered result (unpaginated) — used by the print/send buttons, which export the whole search result, not just the visible page. */
    val allRows: List<CashBoxMovementRow> = emptyList(),
    val pageRows: List<CashBoxMovementRow> = emptyList(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val rangeLabel: String = "0 - 0",
)

@HiltViewModel
class CashBoxListViewModel @Inject constructor(
    private val cashBoxRepository: CashBoxRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val page = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<CashBoxListUiState> = combine(
        query,
        page,
        query.flatMapLatest { cashBoxRepository.search(it) },
    ) { currentQuery, currentPage, allRows ->
        val start = currentPage * PAGE_SIZE
        val pageRows = allRows.drop(start).take(PAGE_SIZE)
        CashBoxListUiState(
            query = currentQuery,
            page = currentPage,
            allRows = allRows,
            pageRows = pageRows,
            hasPrevious = currentPage > 0,
            hasNext = start + PAGE_SIZE < allRows.size,
            rangeLabel = if (allRows.isEmpty()) "0 - 0" else "${start + 1} - ${start + pageRows.size}",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CashBoxListUiState())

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
