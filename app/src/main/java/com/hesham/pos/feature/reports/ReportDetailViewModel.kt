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
import com.hesham.pos.navigation.ReportDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportDetailUiState(
    val report: ReportEntity? = null,
    val customerName: String? = null,
    val itemName: String? = null,
    val categoryName: String? = null,
    val startDate: Instant? = null,
    val endDate: Instant? = null,
    val salesRows: List<SalesLineReportRow> = emptyList(),
    val inventoryRows: List<InventoryReportRow> = emptyList(),
    val debtRows: List<DebtReportRow> = emptyList(),
    val deleted: Boolean = false,
)

@HiltViewModel
class ReportDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val reportsRepository: ReportsRepository,
    private val customersRepository: CustomersRepository,
    private val itemsRepository: ItemsRepository,
    private val categoriesRepository: CategoriesRepository,
) : ViewModel() {

    private val reportId: Long = savedStateHandle.toRoute<ReportDetail>().reportId

    private val deleted = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ReportDetailUiState> = reportsRepository.observeById(reportId)
        .flatMapLatest { report ->
            if (report == null) {
                flowOf(ReportDetailUiState(deleted = deleted.value))
            } else {
                val filters = reportsRepository.decodeFilters(report.filtersJson)
                val filterNames = combine(
                    customersRepository.observe(""),
                    itemsRepository.observe(""),
                    categoriesRepository.observeAll(),
                ) { customers, items, categories ->
                    Triple(
                        filters.customerId?.let { id -> customers.firstOrNull { it.id == id }?.name },
                        filters.itemId?.let { id -> items.firstOrNull { it.id == id }?.name },
                        filters.categoryId?.let { id -> categories.firstOrNull { it.id == id }?.name },
                    )
                }
                val rows = when (report.type) {
                    ReportType.SALES, ReportType.PROFIT -> reportsRepository.observeSalesLineRows(filters)
                        .map { ReportRows(sales = it) }
                    ReportType.INVENTORY -> reportsRepository.observeInventoryRows(filters)
                        .map { ReportRows(inventory = it) }
                    ReportType.DEBT -> reportsRepository.observeDebtRows()
                        .map { ReportRows(debt = it) }
                }
                combine(filterNames, rows, deleted) { names, rowSet, isDeleted ->
                    ReportDetailUiState(
                        report = report,
                        customerName = names.first,
                        itemName = names.second,
                        categoryName = names.third,
                        startDate = filters.startDateEpochMilli?.let { Instant.ofEpochMilli(it) },
                        endDate = filters.endDateEpochMilli?.let { Instant.ofEpochMilli(it) },
                        salesRows = rowSet.sales,
                        inventoryRows = rowSet.inventory,
                        debtRows = rowSet.debt,
                        deleted = isDeleted,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportDetailUiState())

    fun onDelete() {
        val report = uiState.value.report ?: return
        viewModelScope.launch {
            reportsRepository.delete(report)
            deleted.value = true
        }
    }
}

private data class ReportRows(
    val sales: List<SalesLineReportRow> = emptyList(),
    val inventory: List<InventoryReportRow> = emptyList(),
    val debt: List<DebtReportRow> = emptyList(),
)
