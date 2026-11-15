package com.hesham.pos.feature.receipts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.feature.customers.CustomersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val PAGE_SIZE = 100

data class ReceiptListUiState(
    val query: String = "",
    val page: Int = 0,
    val pageRows: List<ReceiptEntity> = emptyList(),
    val customerNames: Map<Long, String> = emptyMap(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val rangeLabel: String = "0 - 0",
)

@HiltViewModel
class ReceiptListViewModel @Inject constructor(
    private val receiptsRepository: ReceiptsRepository,
    customersRepository: CustomersRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val page = MutableStateFlow(0)

    private val customerNames = customersRepository.observe("").map { customers -> customers.associate { it.id to it.name } }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ReceiptListUiState> = combine(
        query,
        page,
        query.flatMapLatest { receiptsRepository.search(it) },
        customerNames,
    ) { currentQuery, currentPage, allRows, names ->
        val start = currentPage * PAGE_SIZE
        val pageRows = allRows.drop(start).take(PAGE_SIZE)
        ReceiptListUiState(
            query = currentQuery,
            page = currentPage,
            pageRows = pageRows,
            customerNames = names,
            hasPrevious = currentPage > 0,
            hasNext = start + PAGE_SIZE < allRows.size,
            rangeLabel = if (allRows.isEmpty()) "0 - 0" else "${start + 1} - ${start + pageRows.size}",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReceiptListUiState())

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
