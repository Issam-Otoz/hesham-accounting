package com.hesham.pos.feature.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.feature.inventory.CategoriesRepository
import com.hesham.pos.feature.inventory.ItemsRepository
import com.hesham.pos.navigation.NewReport
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NewReportUiState(
    val type: ReportType = ReportType.SALES,
    val customers: List<CustomerEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val selectedItem: ItemEntity? = null,
    val selectedCategory: CategoryEntity? = null,
    val startDate: Instant? = null,
    val endDate: Instant? = null,
    val createdReportId: Long? = null,
) {
    /** Inventory reports have no customer dimension. */
    val showCustomerFilter: Boolean get() = type != ReportType.INVENTORY
}

@HiltViewModel
class NewReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
    private val reportsRepository: ReportsRepository,
    dateRangeDefaults: ReportDateRangeDefaults,
) : ViewModel() {

    private val type: ReportType = savedStateHandle.toRoute<NewReport>().type

    private val customers = customersRepository.observe("")
    private val items = itemsRepository.observe("")
    private val categories = categoriesRepository.observeAll()

    private val selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val selectedItem = MutableStateFlow<ItemEntity?>(null)
    private val selectedCategory = MutableStateFlow<CategoryEntity?>(null)
    private val startDate: MutableStateFlow<Instant?>
    private val endDate: MutableStateFlow<Instant?>
    private val createdReportId = MutableStateFlow<Long?>(null)

    init {
        val (defaultStart, defaultEnd) = dateRangeDefaults.range.value
        startDate = MutableStateFlow(defaultStart?.let { Instant.ofEpochMilli(it) })
        endDate = MutableStateFlow(defaultEnd?.let { Instant.ofEpochMilli(it) })
    }

    private val lookupsState = combine(customers, items, categories) { c, i, cat -> Triple(c, i, cat) }
    private val selectionState = combine(selectedCustomer, selectedItem, selectedCategory) { c, i, cat -> Triple(c, i, cat) }
    private val dateState = combine(startDate, endDate) { s, e -> s to e }

    val uiState: StateFlow<NewReportUiState> = combine(
        lookupsState,
        selectionState,
        dateState,
        createdReportId,
    ) { lookups, selection, dates, id ->
        NewReportUiState(
            type = type,
            customers = lookups.first,
            items = lookups.second,
            categories = lookups.third,
            selectedCustomer = selection.first,
            selectedItem = selection.second,
            selectedCategory = selection.third,
            startDate = dates.first,
            endDate = dates.second,
            createdReportId = id,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewReportUiState(type = type))

    fun selectCustomer(customer: CustomerEntity?) {
        selectedCustomer.value = customer
    }

    fun selectItem(item: ItemEntity?) {
        selectedItem.value = item
    }

    fun selectCategory(category: CategoryEntity?) {
        selectedCategory.value = category
    }

    fun onStartDateChange(date: Instant?) {
        startDate.value = date
    }

    fun onEndDateChange(date: Instant?) {
        endDate.value = date
    }

    fun confirmReport() {
        val state = uiState.value
        viewModelScope.launch {
            val filters = ReportFilters(
                customerId = state.selectedCustomer?.id,
                itemId = state.selectedItem?.id,
                categoryId = state.selectedCategory?.id,
                startDateEpochMilli = state.startDate?.toEpochMilli(),
                endDateEpochMilli = state.endDate?.toEpochMilli(),
            )
            val id = reportsRepository.createReport(type, filters)
            createdReportId.value = id
        }
    }
}
