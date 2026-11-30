package com.hesham.pos.feature.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.ui.formatDate

private fun reportTypeTitle(type: ReportType): Int = when (type) {
    ReportType.SALES -> R.string.reports_sales
    ReportType.PROFIT -> R.string.reports_profit
    ReportType.INVENTORY -> R.string.reports_inventory
    ReportType.DEBT -> R.string.reports_debt
}

/** Shared table for all 4 report types — columns adapt per type, confirmed via the file's text dump. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportListRoute(
    onBack: () -> Unit,
    onReportClick: (Long) -> Unit,
    onNewReport: (ReportType) -> Unit,
    viewModel: ReportListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(reportTypeTitle(uiState.type))) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                PrimaryButton(
                    text = stringResource(R.string.report_new_title),
                    onClick = {
                        if (uiState.type == ReportType.DEBT) {
                            viewModel.createDebtReport { id -> onReportClick(id) }
                        } else {
                            onNewReport(uiState.type)
                        }
                    },
                )
            }

            val columns: List<TableColumn<ReportRow>> = buildList {
                add(
                    TableColumn<ReportRow>(stringResource(R.string.purchases_column_number)) {
                        Text("${uiState.rows.indexOf(it) + 1}")
                    },
                )
                add(TableColumn(stringResource(R.string.report_column_number)) { Text(it.number) })
                if (uiState.showCustomerColumn) {
                    add(TableColumn(stringResource(R.string.customer_field_name)) { Text(it.customerName ?: stringResource(R.string.report_filter_all)) })
                }
                if (uiState.showItemCategoryColumns) {
                    add(TableColumn(stringResource(R.string.purchases_column_item)) { Text(it.itemName ?: stringResource(R.string.report_filter_all)) })
                    add(TableColumn(stringResource(R.string.items_column_category)) { Text(it.categoryName ?: stringResource(R.string.report_filter_all)) })
                }
                if (uiState.showDateColumns) {
                    add(TableColumn(stringResource(R.string.report_start_date)) { Text(it.startDate?.formatDate() ?: stringResource(R.string.report_filter_all)) })
                    add(TableColumn(stringResource(R.string.report_end_date)) { Text(it.endDate?.formatDate() ?: stringResource(R.string.report_filter_all)) })
                }
                add(TableColumn(stringResource(R.string.report_column_result_count)) { Text("${it.resultCount}") })
            }

            DataTable(
                columns = columns,
                rows = uiState.rows,
                onRowClick = { onReportClick(it.id) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
