package com.hesham.pos.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DEFAULT_RANGE_DAYS = 30L

data class OverviewUiState(
    val startDate: Instant? = null,
    val endDate: Instant? = null,
    val isLoading: Boolean = true,
    val data: OverviewData? = null,
)

/**
 * Overview — Figma node 1:1549, actual design per the client's follow-up screenshot: date range,
 * four stat cards (sales/profit/capital/debts) each with a vs-previous-period change, and a daily
 * trend chart per metric. See [OverviewRepository]'s doc comment for the capital/debt judgment calls.
 */
@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val dateRangeDefaults: ReportDateRangeDefaults,
    private val overviewRepository: OverviewRepository,
) : ViewModel() {

    private val startDate: MutableStateFlow<Instant?>
    private val endDate: MutableStateFlow<Instant?>
    private val isLoading = MutableStateFlow(true)
    private val data = MutableStateFlow<OverviewData?>(null)

    init {
        val (defaultStart, defaultEnd) = dateRangeDefaults.range.value
        val initialEnd = defaultEnd?.let { Instant.ofEpochMilli(it) } ?: Instant.now()
        val initialStart = defaultStart?.let { Instant.ofEpochMilli(it) }
            ?: initialEnd.atZone(ZoneId.systemDefault()).toLocalDate().minusDays(DEFAULT_RANGE_DAYS - 1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant()
        startDate = MutableStateFlow(initialStart)
        endDate = MutableStateFlow(initialEnd)
        reload()
    }

    val uiState: StateFlow<OverviewUiState> = combine(startDate, endDate, isLoading, data) { s, e, loading, d ->
        OverviewUiState(s, e, loading, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun onStartDateChange(date: Instant?) {
        if (date == null) return
        startDate.value = date
        persist()
        reload()
    }

    fun onEndDateChange(date: Instant?) {
        if (date == null) return
        endDate.value = date
        persist()
        reload()
    }

    private fun persist() {
        dateRangeDefaults.set(startDate.value?.toEpochMilli(), endDate.value?.toEpochMilli())
    }

    private fun reload() {
        val start = startDate.value?.toLocalDateOrNull() ?: return
        val end = endDate.value?.toLocalDateOrNull() ?: return
        viewModelScope.launch {
            isLoading.value = true
            data.value = overviewRepository.load(start, end)
            isLoading.value = false
        }
    }

    private fun Instant.toLocalDateOrNull(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()
}
