package com.hesham.pos.feature.customers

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
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.Pager
import com.hesham.pos.core.designsystem.components.PrimaryButton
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
fun CustomerListRoute(
    onBack: () -> Unit,
    onNewCustomer: () -> Unit,
    onCustomerClick: (Long) -> Unit,
    viewModel: CustomerListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    CustomerListScreen(
        uiState = uiState,
        onBack = onBack,
        onNewCustomer = onNewCustomer,
        onCustomerClick = onCustomerClick,
        onQueryChange = viewModel::onQueryChange,
        onNextPage = viewModel::onNextPage,
        onPreviousPage = viewModel::onPreviousPage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    uiState: CustomerListUiState,
    onBack: () -> Unit,
    onNewCustomer: () -> Unit,
    onCustomerClick: (Long) -> Unit,
    onQueryChange: (String) -> Unit,
    onNextPage: () -> Unit,
    onPreviousPage: () -> Unit,
) {
    val isExpanded = rememberIsExpandedWidth()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_customers)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PrimaryButton(text = stringResource(R.string.customers_new), onClick = onNewCustomer)
                SearchField(
                    query = uiState.query,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(R.string.search_hint),
                )
            }

            Column(modifier = Modifier.weight(1f).padding(top = 16.dp)) {
                if (isExpanded) {
                    CustomerTable(rows = uiState.pageRows, onRowClick = { onCustomerClick(it.id) })
                } else {
                    CustomerList(rows = uiState.pageRows, onRowClick = { onCustomerClick(it.id) })
                }
            }

            Pager(
                rangeLabel = uiState.rangeLabel,
                onPrevious = onPreviousPage,
                onNext = onNextPage,
                hasPrevious = uiState.hasPrevious,
                hasNext = uiState.hasNext,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun CustomerTable(rows: List<CustomerEntity>, onRowClick: (CustomerEntity) -> Unit) {
    val columns = listOf(
        TableColumn<CustomerEntity>(stringResource(R.string.customers_column_number)) { Text("${rows.indexOf(it) + 1}") },
        TableColumn(stringResource(R.string.customers_column_name)) { Text(it.name) },
        TableColumn(stringResource(R.string.customers_column_code)) { Text(it.code) },
        TableColumn(stringResource(R.string.customers_column_level)) { Text(levelLabel(it.priceLevel)) },
        TableColumn(stringResource(R.string.customers_column_address)) { Text(it.address.orEmpty()) },
        TableColumn(stringResource(R.string.customers_column_last_visit)) {
            Text(it.lastVisit?.formatDate() ?: stringResource(R.string.date_not_available))
        },
        TableColumn(stringResource(R.string.customers_column_balance)) { BalanceText(it.balance) },
    )
    DataTable(columns = columns, rows = rows, onRowClick = onRowClick)
}

@Composable
private fun CustomerList(rows: List<CustomerEntity>, onRowClick: (CustomerEntity) -> Unit) {
    LazyColumn {
        items(rows) { customer ->
            ListItem(
                headlineContent = { Text(customer.name) },
                supportingContent = { Text("${customer.code} · ${customer.address.orEmpty()}") },
                trailingContent = { BalanceText(customer.balance) },
                modifier = Modifier.fillMaxWidth().clickable { onRowClick(customer) },
            )
        }
    }
}

@Composable
private fun BalanceText(balance: Money) {
    Text(
        text = balance.formatUsd(),
        color = if (balance > Money.ZERO) BalanceDebt else BalanceCredit,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
fun levelLabel(priceLevel: Int): String = when (priceLevel) {
    1 -> stringResource(R.string.customer_level_value_1)
    2 -> stringResource(R.string.customer_level_value_2)
    else -> stringResource(R.string.customer_level_value_3)
}
