package com.hesham.pos.feature.reports

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Session-scoped (not persisted) date range set on the Overview screen, used to pre-fill the
 * date fields on a subsequently-created report of any type. Overview (node `1:1549`) has no
 * content beyond a date range, so this is this phase's reading of what that range is *for*.
 */
@Singleton
class ReportDateRangeDefaults @Inject constructor() {
    private val _range = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    val range: StateFlow<Pair<Long?, Long?>> = _range.asStateFlow()

    fun set(startEpochMilli: Long?, endEpochMilli: Long?) {
        _range.value = startEpochMilli to endEpochMilli
    }
}
