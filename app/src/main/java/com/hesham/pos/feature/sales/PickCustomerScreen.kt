package com.hesham.pos.feature.sales

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.displayPhone
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickCustomerScreen(
    uiState: NewInvoiceUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCustomer: (CustomerEntity) -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_new_invoice)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SearchField(
                query = uiState.customerSearchQuery,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.pick_customer_search_hint),
                modifier = Modifier.fillMaxWidth(),
            )

            uiState.selectedCustomer?.let { customer ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text(customer.code, style = MaterialTheme.typography.bodySmall)
                    customer.displayPhone()?.let { Text("${stringResource(R.string.customer_field_phone)} : $it") }
                    customer.address?.let { Text("${stringResource(R.string.customer_field_address)} : $it") }
                    Text(
                        text = "${stringResource(R.string.pick_customer_balance)} : ${uiState.formatUsdAmount(customer.balance)}",
                        color = if (customer.balance > Money.ZERO) BalanceDebt else BalanceCredit,
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.action_done),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            } ?: LazyColumn(modifier = Modifier.weight(1f)) {
                items(uiState.customerResults) { customer ->
                    ListItem(
                        headlineContent = { Text(customer.name) },
                        supportingContent = { Text(customer.code) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCustomer(customer) },
                    )
                }
            }
        }
    }
}
