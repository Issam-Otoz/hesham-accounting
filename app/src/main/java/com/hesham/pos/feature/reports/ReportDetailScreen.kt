package com.hesham.pos.feature.reports

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.designsystem.components.ConfirmDialog
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.TablePrintRenderer
import com.hesham.pos.core.printing.dispatchPrint
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun reportDetailTitle(type: ReportType): Int = when (type) {
    ReportType.SALES -> R.string.report_detail_sales
    ReportType.PROFIT -> R.string.report_detail_profit
    ReportType.INVENTORY -> R.string.report_detail_inventory
    ReportType.DEBT -> R.string.report_detail_debt
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailRoute(
    onBack: () -> Unit,
    viewModel: ReportDetailViewModel = hiltViewModel(),
    printSettingsViewModel: PrintSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val printSettings by printSettingsViewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    val report = uiState.report ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(reportDetailTitle(report.type))) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            // navigationBarsPadding: on the client's Samsung tablet the last button ("حذف") sat
            // under the taskbar — a custom bottomBar gets no inset handling in edge-to-edge.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.action_send),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildReportPrintDocument(context, report, uiState)
                            val bitmap = TablePrintRenderer.render(context, doc)
                            val uri = PdfExporter.export(context, bitmap, report.number)
                            ShareSender.share(context, uri)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_print),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildReportPrintDocument(context, report, uiState)
                            val bitmap = TablePrintRenderer.render(context, doc, fitWidth = printSettings.receiptFitWidth)
                            dispatchPrint(context, printSettings, report.number, bitmap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${stringResource(R.string.report_column_number)} : ${report.number}")
            if (report.type != ReportType.DEBT) {
                if (report.type != ReportType.INVENTORY) {
                    Text("${stringResource(R.string.customer_field_name)} : ${uiState.customerName ?: stringResource(R.string.report_filter_all)}")
                }
                Text("${stringResource(R.string.purchases_column_item)} : ${uiState.itemName ?: stringResource(R.string.report_filter_all)}")
                Text("${stringResource(R.string.items_column_category)} : ${uiState.categoryName ?: stringResource(R.string.report_filter_all)}")
                Text("${stringResource(R.string.report_start_date)} : ${uiState.startDate?.formatDate() ?: stringResource(R.string.report_filter_all)}")
                Text("${stringResource(R.string.report_end_date)} : ${uiState.endDate?.formatDate() ?: stringResource(R.string.report_filter_all)}")
            }

            Column(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (report.type) {
                    ReportType.SALES -> {
                        val columns = listOf(
                            TableColumn<SalesLineReportRow>(stringResource(R.string.invoices_column_date)) { Text(it.date.formatDate()) },
                            TableColumn(stringResource(R.string.invoices_column_invoice_number)) { Text(it.invoiceNumber) },
                            TableColumn(stringResource(R.string.invoices_column_customer)) { Text(it.customerName) },
                            TableColumn(stringResource(R.string.purchases_column_item)) { Text(it.itemName) },
                            TableColumn(stringResource(R.string.invoice_line_column_qty)) { Text(it.qty.formatQty()) },
                            TableColumn(stringResource(R.string.invoice_line_column_price)) { Text(it.unitPrice.formatUsd()) },
                            TableColumn(stringResource(R.string.invoice_line_column_total)) { Text(it.lineTotal.formatUsd()) },
                        )
                        // Client: "بجداول التقارير بده يكون دائماً بسفل الصفحة جمع للأعمدة" — a
                        // totals row for every report table's summable columns.
                        val footer = listOf(
                            stringResource(R.string.report_column_total_row), "", "", "",
                            uiState.salesRows.sumOf { it.qty }.formatQty(), "",
                            uiState.salesRows.fold(Money.ZERO) { acc, r -> acc + r.lineTotal }.formatUsd(),
                        )
                        DataTable(columns = columns, rows = uiState.salesRows, footerValues = footer)
                    }
                    ReportType.PROFIT -> {
                        val columns = listOf(
                            TableColumn<SalesLineReportRow>(stringResource(R.string.invoices_column_date)) { Text(it.date.formatDate()) },
                            TableColumn(stringResource(R.string.invoices_column_invoice_number)) { Text(it.invoiceNumber) },
                            TableColumn(stringResource(R.string.invoices_column_customer)) { Text(it.customerName) },
                            TableColumn(stringResource(R.string.purchases_column_item)) { Text(it.itemName) },
                            TableColumn(stringResource(R.string.invoice_line_column_qty)) { Text(it.qty.formatQty()) },
                            TableColumn(stringResource(R.string.report_column_profit)) { Text(it.profit.formatUsd()) },
                        )
                        val footer = listOf(
                            stringResource(R.string.report_column_total_row), "", "", "",
                            uiState.salesRows.sumOf { it.qty }.formatQty(),
                            uiState.salesRows.fold(Money.ZERO) { acc, r -> acc + r.profit }.formatUsd(),
                        )
                        DataTable(columns = columns, rows = uiState.salesRows, footerValues = footer)
                    }
                    ReportType.INVENTORY -> {
                        val columns = listOf(
                            TableColumn<InventoryReportRow>(stringResource(R.string.items_column_code)) { Text(it.itemCode) },
                            TableColumn(stringResource(R.string.purchases_column_item)) { Text(it.itemName) },
                            TableColumn(stringResource(R.string.items_column_category)) { Text(it.categoryName) },
                            TableColumn(stringResource(R.string.items_column_qty)) { Text(it.qtyOnHand.formatQty()) },
                            TableColumn(stringResource(R.string.items_column_avg_cost)) { Text(it.avgCost.formatUsd()) },
                            TableColumn(stringResource(R.string.items_column_total)) { Text(it.totalCost.formatUsd()) },
                        )
                        val footer = listOf(
                            stringResource(R.string.report_column_total_row), "", "",
                            uiState.inventoryRows.sumOf { it.qtyOnHand }.formatQty(), "",
                            uiState.inventoryRows.fold(Money.ZERO) { acc, r -> acc + r.totalCost }.formatUsd(),
                        )
                        DataTable(columns = columns, rows = uiState.inventoryRows, footerValues = footer)
                    }
                    ReportType.DEBT -> {
                        val columns = listOf(
                            TableColumn<DebtReportRow>(stringResource(R.string.customers_column_code)) { Text(it.customerCode) },
                            TableColumn(stringResource(R.string.customer_field_name)) { Text(it.customerName) },
                            TableColumn(stringResource(R.string.report_column_debt)) { Text(it.debt.formatUsd()) },
                        )
                        val footer = listOf(
                            stringResource(R.string.report_column_total_row), "",
                            uiState.debtRows.fold(Money.ZERO) { acc, r -> acc + r.debt }.formatUsd(),
                        )
                        DataTable(columns = columns, rows = uiState.debtRows, footerValues = footer)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            cancelLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showDeleteConfirm = false
                viewModel.onDelete()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
