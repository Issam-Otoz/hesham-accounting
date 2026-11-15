package com.hesham.pos.feature.receipts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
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
import com.hesham.pos.core.database.entities.ReceiptEntity
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.Pager
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.rememberIsExpandedWidth

/** Receipts table — Figma node 1:588. Designer note: "search here is by customer name or receipt number." */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptListRoute(
    onBack: () -> Unit,
    onReceiptClick: (Long) -> Unit,
    viewModel: ReceiptListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isExpanded = rememberIsExpandedWidth()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_receipts)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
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
                        TableColumn<ReceiptEntity>(stringResource(R.string.receipts_column_number)) {
                            Text("${uiState.pageRows.indexOf(it) + 1}")
                        },
                        TableColumn(stringResource(R.string.receipts_column_receipt_number)) { Text(it.number) },
                        TableColumn(stringResource(R.string.receipts_column_customer)) { Text(uiState.customerNames[it.customerId].orEmpty()) },
                        TableColumn(stringResource(R.string.receipts_column_date)) { Text(it.date.formatDate()) },
                        TableColumn(stringResource(R.string.receipts_column_amount)) { Text(it.amountUsd.formatUsd()) },
                        TableColumn(stringResource(R.string.receipts_column_balance)) { ReceiptBalanceText(it.balanceAfter) },
                    )
                    DataTable(columns = columns, rows = uiState.pageRows, onRowClick = { onReceiptClick(it.id) })
                } else {
                    LazyColumn {
                        items(uiState.pageRows) { receipt ->
                            ListItem(
                                headlineContent = { Text(receipt.number) },
                                supportingContent = { Text(uiState.customerNames[receipt.customerId].orEmpty()) },
                                trailingContent = { Text(receipt.amountUsd.formatUsd()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onReceiptClick(receipt.id) },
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

@Composable
private fun ReceiptBalanceText(balance: Money) {
    Text(
        text = balance.formatUsd(),
        color = if (balance > Money.ZERO) BalanceDebt else BalanceCredit,
        style = MaterialTheme.typography.bodyMedium,
    )
}
