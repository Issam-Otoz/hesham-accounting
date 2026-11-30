package com.hesham.pos.feature.sales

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
import com.hesham.pos.core.database.entities.SalesInvoiceEntity
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.rememberIsExpandedWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesInvoiceListRoute(
    onBack: () -> Unit,
    onInvoiceClick: (Long) -> Unit,
    viewModel: SalesInvoiceListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isExpanded = rememberIsExpandedWidth()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_sales_invoices)) },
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
                SearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = stringResource(R.string.search_hint),
                )
            }
            if (isExpanded) {
                val columns = listOf(
                    TableColumn<SalesInvoiceEntity>(stringResource(R.string.invoices_column_number)) {
                        Text("${uiState.invoices.indexOf(it) + 1}")
                    },
                    TableColumn(stringResource(R.string.invoices_column_invoice_number)) { Text(it.number) },
                    TableColumn(stringResource(R.string.invoices_column_customer)) { Text(uiState.customerNames[it.customerId].orEmpty()) },
                    TableColumn(stringResource(R.string.invoices_column_date)) { Text(it.date.formatDate()) },
                    TableColumn(stringResource(R.string.invoices_column_total)) { Text(it.totalUsd.formatUsd()) },
                    TableColumn(stringResource(R.string.invoices_column_balance)) { InvoiceBalanceText(it.balanceAfter) },
                )
                DataTable(columns = columns, rows = uiState.invoices, onRowClick = { onInvoiceClick(it.id) })
            } else {
                LazyColumn {
                    items(uiState.invoices) { invoice ->
                        ListItem(
                            headlineContent = { Text(invoice.number) },
                            supportingContent = { Text(uiState.customerNames[invoice.customerId].orEmpty()) },
                            trailingContent = { Text(invoice.totalUsd.formatUsd()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onInvoiceClick(invoice.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceBalanceText(balance: Money) {
    Text(
        text = balance.formatUsd(),
        color = when {
            balance > Money.ZERO -> BalanceDebt
            balance < Money.ZERO -> BalanceCredit
            else -> MaterialTheme.colorScheme.onSurface
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}
