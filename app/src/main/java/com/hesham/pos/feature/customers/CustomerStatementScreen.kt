package com.hesham.pos.feature.customers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerStatementRoute(
    onBack: () -> Unit,
    onInvoiceClick: (Long) -> Unit,
    onReceiptClick: (Long) -> Unit,
    viewModel: CustomerStatementViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.customer_movement)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            uiState.customer?.let {
                Text("${stringResource(R.string.customer_field_name)} : ${it.name}")
                Text("${stringResource(R.string.customers_column_code)} : ${it.code}")
            }

            val columns = listOf(
                TableColumn<StatementEntry>(stringResource(R.string.statement_column_number)) {
                    Text("${uiState.entries.indexOf(it) + 1}")
                },
                TableColumn(stringResource(R.string.statement_column_doc_type)) {
                    Text(
                        stringResource(
                            if (it is StatementEntry.InvoiceEntry) R.string.statement_doc_type_invoice else R.string.statement_doc_type_receipt,
                        ),
                    )
                },
                TableColumn(stringResource(R.string.statement_column_doc_number)) { Text(it.number) },
                TableColumn(stringResource(R.string.statement_column_date)) { Text(it.date.formatDate()) },
                TableColumn(stringResource(R.string.statement_column_amount)) { Text(it.amount.formatUsd()) },
                TableColumn(stringResource(R.string.statement_column_balance)) { entry -> StatementBalanceText(entry.balanceAfter) },
            )
            DataTable(
                columns = columns,
                rows = uiState.entries,
                modifier = Modifier.padding(top = 16.dp),
                onRowClick = { entry ->
                    when (entry) {
                        is StatementEntry.InvoiceEntry -> onInvoiceClick(entry.invoice.id)
                        is StatementEntry.ReceiptEntry -> onReceiptClick(entry.receipt.id)
                    }
                },
            )
        }
    }
}

@Composable
private fun StatementBalanceText(balance: Money) {
    Text(
        text = balance.formatUsd(),
        color = if (balance > Money.ZERO) BalanceDebt else BalanceCredit,
        style = MaterialTheme.typography.bodyMedium,
    )
}
