package com.hesham.pos.feature.cashbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.Pager
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.TablePrintRenderer
import com.hesham.pos.core.printing.dispatchPrint
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.rememberIsExpandedWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun onCashBoxRowClick(
    row: CashBoxMovementRow,
    onInvoiceClick: (Long) -> Unit,
    onDepositClick: (Long) -> Unit,
    onReceiptClick: (Long) -> Unit,
) {
    when (val source = row.source) {
        is CashBoxSource.SalesInvoice -> onInvoiceClick(source.invoice.id)
        is CashBoxSource.Deposit -> onDepositClick(source.deposit.id)
        is CashBoxSource.Receipt -> onReceiptClick(source.receipt.id)
    }
}

/** Cash box ledger — Figma's "حركة الصندوق". Designer note: "search here is by document number." */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashBoxListRoute(
    onBack: () -> Unit,
    onAddMovement: () -> Unit,
    onInvoiceClick: (Long) -> Unit,
    onDepositClick: (Long) -> Unit,
    onReceiptClick: (Long) -> Unit,
    viewModel: CashBoxListViewModel = hiltViewModel(),
    printSettingsViewModel: PrintSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val printSettings by printSettingsViewModel.uiState.collectAsState()
    val isExpanded = rememberIsExpandedWidth()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cash_box_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = onAddMovement) {
                        Icon(Icons.Filled.Add, stringResource(R.string.cash_box_add_movement))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            SearchField(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.search_hint),
                modifier = Modifier.padding(bottom = 16.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                if (isExpanded) {
                    val columns = listOf(
                        TableColumn<CashBoxMovementRow>(stringResource(R.string.cash_box_column_number)) {
                            Text("${uiState.pageRows.indexOf(it) + 1}")
                        },
                        TableColumn(stringResource(R.string.cash_box_column_doc_number)) { Text(it.source.documentNumber) },
                        TableColumn(stringResource(R.string.cash_box_column_date)) { Text(it.source.date.formatDate()) },
                        TableColumn(stringResource(R.string.cash_box_column_type)) { Text(stringResource(it.source.typeLabel())) },
                        TableColumn(stringResource(R.string.cash_box_column_amount)) { Text(it.source.cashAmount.formatUsd()) },
                        TableColumn(stringResource(R.string.cash_box_column_balance)) { Text(it.balanceAfter.formatUsd()) },
                    )
                    DataTable(
                        columns = columns,
                        rows = uiState.pageRows,
                        onRowClick = { row -> onCashBoxRowClick(row, onInvoiceClick, onDepositClick, onReceiptClick) },
                    )
                } else {
                    LazyColumn {
                        items(uiState.pageRows) { row ->
                            ListItem(
                                headlineContent = { Text(row.source.documentNumber) },
                                supportingContent = { Text(stringResource(row.source.typeLabel())) },
                                trailingContent = { Text(row.source.cashAmount.formatUsd()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCashBoxRowClick(row, onInvoiceClick, onDepositClick, onReceiptClick) },
                            )
                        }
                    }
                }
            }

            Pager(
                rangeLabel = uiState.rangeLabel,
                onPrevious = viewModel::onPreviousPage,
                onNext = viewModel::onNextPage,
                hasPrevious = uiState.hasPrevious,
                hasNext = uiState.hasNext,
                modifier = Modifier.padding(top = 8.dp),
            )

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.action_send),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildCashBoxPrintDocument(context, uiState.allRows)
                            val bitmap = TablePrintRenderer.render(context, doc)
                            val uri = PdfExporter.export(context, bitmap, context.getString(R.string.cash_box_title))
                            ShareSender.share(context, uri)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_print),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildCashBoxPrintDocument(context, uiState.allRows)
                            val bitmap = TablePrintRenderer.render(context, doc, fitWidth = printSettings.receiptFitWidth)
                            dispatchPrint(context, printSettings, context.getString(R.string.cash_box_title), bitmap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
