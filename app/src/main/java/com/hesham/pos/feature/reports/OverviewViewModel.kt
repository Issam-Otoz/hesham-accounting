package com.hesham.pos.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OverviewUiState(
    val startDate: Instant? = null,
    val endDate: Instant? = null,
)

/**
 * Overview — Figma node 1:1549. The file's text dump shows only a title plus "من تاريخ"/"إلى
 * تاريخ" date fields, nothing else — so this screen's job, as read here, is to set the default
 * date range that pre-fills a subsequently-created report of any type (see [ReportDateRangeDefaults]).
 */
@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val dateRangeDefaults: ReportDateRangeDefaults,
) : ViewModel() {

    private val startDate: MutableStateFlow<Instant?>
    private val endDate: MutableStateFlow<Instant?>

    init {
        val (defaultStart, defaultEnd) = dateRangeDefaults.range.value
        startDate = MutableStateFlow(defaultStart?.let { Instant.ofEpochMilli(it) })
        endDate = MutableStateFlow(defaultEnd?.let { Instant.ofEpochMilli(it) })
    }

    val uiState: StateFlow<OverviewUiState> = combine(startDate, endDate) { s, e -> OverviewUiState(s, e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun onStartDateChange(date: Instant?) {
        startDate.value = date
        persist()
    }

    fun onEndDateChange(date: Instant?) {
        endDate.value = date
        persist()
    }

    private fun persist() {
        dateRangeDefaults.set(startDate.value?.toEpochMilli(), endDate.value?.toEpochMilli())
    }
}
