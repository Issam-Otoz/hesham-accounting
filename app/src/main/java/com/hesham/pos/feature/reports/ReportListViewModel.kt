package com.hesham.pos.feature.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hesham.pos.core.database.entities.ReportEntity
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.feature.customers.CustomersRepository
import com.hesham.pos.feature.inventory.CategoriesRepository
import com.hesham.pos.feature.inventory.ItemsRepository
import com.hesham.pos.navigation.ReportList
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportRow(
    val id: Long,
    val number: String,
    val createdAt: Instant,
    val customerName: String?,
    val itemName: String?,
    val categoryName: String?,
    val startDate: Instant?,
    val endDate: Instant?,
    val resultCount: Int,
)

data class ReportListUiState(
    val type: ReportType = ReportType.SALES,
    val rows: List<ReportRow> = emptyList(),
) {
    /** Debt reports have no filters to show as columns — only Sales/Profit show a customer column. */
    val showCustomerColumn: Boolean get() = type == ReportType.SALES || type == ReportType.PROFIT
    val showItemCategoryColumns: Boolean get() = type != ReportType.DEBT
    val showDateColumns: Boolean get() = type != ReportType.DEBT
}

@HiltViewModel
class ReportListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val reportsRepository: ReportsRepository,
    customersRepository: CustomersRepository,
    itemsRepository: ItemsRepository,
    categoriesRepository: CategoriesRepository,
) : ViewModel() {

    private val type: ReportType = savedStateHandle.toRoute<ReportList>().type

    private val customerNames = customersRepository.observe("").map { customers -> customers.associate { it.id to it.name } }
    private val itemNames = itemsRepository.observe("").map { items -> items.associate { it.id to it.name } }
    private val categoryNames = categoriesRepository.observeAll().map { categories -> categories.associate { it.id to it.name } }

    private val rows = MutableStateFlow<List<ReportRow>>(emptyList())

    val uiState: StateFlow<ReportListUiState> = rows
        .map { ReportListUiState(type = type, rows = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportListUiState(type = type))

    /** Debt reports have no filter form (designer note: "shows all debts as of today") — create straight away. */
    fun createDebtReport(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = reportsRepository.createReport(ReportType.DEBT, ReportFilters())
            onCreated(id)
        }
    }

    init {
        viewModelScope.launch {
            combine(
                reportsRepository.observeByType(type),
                customerNames,
                itemNames,
                categoryNames,
            ) { reports, custNames, itNames, catNames -> ReportLookups(reports, custNames, itNames, catNames) }
                .collect { lookups ->
                    rows.value = lookups.reports.map { report ->
                        val filters = reportsRepository.decodeFilters(report.filtersJson)
                        ReportRow(
                            id = report.id,
                            number = report.number,
                            createdAt = report.createdAt,
                            customerName = filters.customerId?.let { lookups.customerNames[it] },
                            itemName = filters.itemId?.let { lookups.itemNames[it] },
                            categoryName = filters.categoryId?.let { lookups.categoryNames[it] },
                            startDate = filters.startDateEpochMilli?.let { Instant.ofEpochMilli(it) },
                            endDate = filters.endDateEpochMilli?.let { Instant.ofEpochMilli(it) },
                            resultCount = reportsRepository.countResults(report),
                        )
                    }
                }
        }
    }
}

private data class ReportLookups(
    val reports: List<ReportEntity>,
    val customerNames: Map<Long, String>,
    val itemNames: Map<Long, String>,
    val categoryNames: Map<Long, String>,
)
