package com.hesham.pos.feature.inventory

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemMovementRoute(
    onBack: () -> Unit,
    onInvoiceClick: (Long) -> Unit,
    onPurchaseLineClick: (Long) -> Unit,
    viewModel: ItemMovementViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.item_movement)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            uiState.item?.let { Text("${stringResource(R.string.item_field_name)} : ${it.name}") }

            val columns = listOf(
                TableColumn<MovementEntry>(stringResource(R.string.movement_column_number)) {
                    Text("${uiState.entries.indexOf(it) + 1}")
                },
                TableColumn(stringResource(R.string.movement_column_doc_type)) {
                    Text(
                        stringResource(
                            if (it is MovementEntry.SaleEntry) R.string.movement_doc_type_sale else R.string.movement_doc_type_purchase,
                        ),
                    )
                },
                TableColumn(stringResource(R.string.movement_column_doc_number)) { Text(it.docNumber) },
                TableColumn(stringResource(R.string.movement_column_date)) { Text(it.date.formatDate()) },
                TableColumn(stringResource(R.string.movement_column_qty)) { Text(it.qty.formatQty()) },
                TableColumn(stringResource(R.string.movement_column_price)) { Text(it.price?.formatUsd().orEmpty()) },
            )
            DataTable(
                columns = columns,
                rows = uiState.entries,
                modifier = Modifier.padding(top = 16.dp),
                onRowClick = {
                    when (it) {
                        is MovementEntry.SaleEntry -> onInvoiceClick(it.invoiceId)
                        is MovementEntry.PurchaseEntry -> onPurchaseLineClick(it.lineId)
                    }
                },
            )
        }
    }
}
