package com.hesham.pos.feature.purchases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.ConfirmDialog
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseDetailRoute(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: PurchaseDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    val detail = uiState.detail ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.purchase_detail_title)) },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${stringResource(R.string.purchase_detail_invoice_number)} : ${detail.invoice.number}")
            Text("${stringResource(R.string.purchases_column_item)} : ${detail.item.name}")
            Text("${stringResource(R.string.purchases_column_item_code)} : ${detail.item.code}")
            Text("${stringResource(R.string.purchases_column_qty)} : ${detail.line.qty}")
            Text("${stringResource(R.string.purchases_column_price)} : ${detail.line.unitCost.formatUsd()}")
            Text("${stringResource(R.string.purchases_column_total)} : ${(detail.line.unitCost * detail.line.qty.toBigDecimal()).formatUsd()}")
            Text("${stringResource(R.string.purchases_column_date)} : ${detail.invoice.date.formatDate()}")

            if (!detail.isLatest) {
                Text(
                    text = stringResource(R.string.purchase_not_latest_warning),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.action_edit),
                    onClick = { onEdit(detail.line.id) },
                    enabled = detail.isLatest,
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDeleteConfirm = true },
                    enabled = detail.isLatest,
                    modifier = Modifier.fillMaxWidth(),
                )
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
