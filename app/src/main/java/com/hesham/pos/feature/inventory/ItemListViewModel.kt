package com.hesham.pos.feature.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.ItemEntity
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

enum class StockFilter { ALL, IN_STOCK, OUT_OF_STOCK, LOW_STOCK }

data class ItemListUiState(
    val query: String = "",
    val page: Int = 0,
    val pageRows: List<ItemEntity> = emptyList(),
    val categoryNames: Map<Long, String> = emptyMap(),
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: Long? = null,
    val stockFilter: StockFilter = StockFilter.ALL,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val rangeLabel: String = "0 - 0",
)

@HiltViewModel
class ItemListViewModel @Inject constructor(
    private val itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val page = MutableStateFlow(0)
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val stockFilter = MutableStateFlow(StockFilter.ALL)
    private val categories = categoriesRepository.observeAll()
    private val categoryNames = categories.map { list -> list.associate { it.id to it.name } }

    private val filterState = combine(selectedCategoryId, stockFilter, categories) { categoryId, stock, categoryList ->
        Triple(categoryId, stock, categoryList)
    }
    private val pagingState = combine(query, page) { q, p -> q to p }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ItemListUiState> = combine(
        pagingState,
        query.flatMapLatest { itemsRepository.observe(it) },
        categoryNames,
        filterState,
    ) { paging, allRows, categoryNameMap, filters ->
        val (currentQuery, currentPage) = paging
        val (categoryId, stock, categoryList) = filters

        val filteredRows = allRows
            .filter { categoryId == null || it.categoryId == categoryId }
            .filter {
                when (stock) {
                    StockFilter.ALL -> true
                    StockFilter.OUT_OF_STOCK -> it.qtyOnHand <= 0
                    StockFilter.LOW_STOCK -> it.qtyOnHand in 1..it.lowStockThreshold
                    StockFilter.IN_STOCK -> it.qtyOnHand > it.lowStockThreshold
                }
            }
        val start = currentPage * PAGE_SIZE
        val pageRows = filteredRows.drop(start).take(PAGE_SIZE)
        ItemListUiState(
            query = currentQuery,
            page = currentPage,
            pageRows = pageRows,
            categoryNames = categoryNameMap,
            categories = categoryList,
            selectedCategoryId = categoryId,
            stockFilter = stock,
            hasPrevious = currentPage > 0,
            hasNext = start + PAGE_SIZE < filteredRows.size,
            rangeLabel = if (filteredRows.isEmpty()) "0 - 0" else "${start + 1} - ${start + pageRows.size}",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemListUiState())

    fun onQueryChange(value: String) {
        query.value = value
        page.value = 0
    }

    fun onCategoryFilterChange(categoryId: Long?) {
        selectedCategoryId.value = categoryId
        page.value = 0
    }

    fun onStockFilterChange(filter: StockFilter) {
        stockFilter.value = filter
        page.value = 0
    }

    fun onNextPage() {
        page.update { it + 1 }
    }

    fun onPreviousPage() {
        page.update { (it - 1).coerceAtLeast(0) }
    }
}
