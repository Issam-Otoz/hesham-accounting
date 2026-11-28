package com.hesham.pos.feature.reports

import kotlinx.serialization.Serializable

/**
 * Stored as [com.hesham.pos.core.database.entities.ReportEntity.filtersJson]. A null field means
 * the designer's "الفراغ يلي بيبقى فارغ بيعتبره الكل" — left blank, matches everything.
 */
@Serializable
data class ReportFilters(
    val customerId: Long? = null,
    val itemId: Long? = null,
    val categoryId: Long? = null,
    val startDateEpochMilli: Long? = null,
    val endDateEpochMilli: Long? = null,
)
