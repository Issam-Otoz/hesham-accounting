package com.hesham.pos.feature.purchases

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.Pager
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.rememberIsExpandedWidth

/** Purchases table — Figma node 1:665. Per-line grain (no separate detail node exists for purchases). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseListRoute(
    onBack: () -> Unit,
    onNewPurchase: () -> Unit,
    onRowClick: (Long) -> Unit,
    viewModel: PurchaseListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isExpanded = rememberIsExpandedWidth()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_purchase_invoices)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PrimaryButton(text = stringResource(R.string.purchase_new), onClick = onNewPurchase)
                SearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = stringResource(R.string.search_hint),
                )
            }

            Column(modifier = Modifier.weight(1f).padding(top = 16.dp)) {
                if (isExpanded) {
                    val columns = listOf(
                        TableColumn<PurchaseLineRow>(stringResource(R.string.purchases_column_number)) {
                            Text("${uiState.pageRows.indexOf(it) + 1}")
                        },
                        TableColumn(stringResource(R.string.purchases_column_invoice_number)) { Text(it.purchaseNumber) },
                        TableColumn(stringResource(R.string.purchases_column_item)) { Text(it.itemName) },
                        TableColumn(stringResource(R.string.purchases_column_item_code)) { Text(it.itemCode) },
                        TableColumn(stringResource(R.string.purchases_column_qty)) { Text(it.qty.formatQty()) },
                        TableColumn(stringResource(R.string.purchases_column_price)) { Text(it.unitCost.formatUsd()) },
                        TableColumn(stringResource(R.string.purchases_column_total)) { Text(it.lineTotal.formatUsd()) },
                        TableColumn(stringResource(R.string.purchases_column_net_total)) { Text(it.invoiceTotal.formatUsd()) },
                        TableColumn(stringResource(R.string.purchases_column_date)) { Text(it.date.formatDate()) },
                    )
                    DataTable(columns = columns, rows = uiState.pageRows, onRowClick = { onRowClick(it.lineId) })
                } else {
                    LazyColumn {
                        items(uiState.pageRows) { row ->
                            ListItem(
                                headlineContent = { Text(row.itemName) },
                                supportingContent = { Text("${row.purchaseNumber} · ${row.itemCode}") },
                                trailingContent = { Text(row.lineTotal.formatUsd()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onRowClick(row.lineId) },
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
        }
    }
}
