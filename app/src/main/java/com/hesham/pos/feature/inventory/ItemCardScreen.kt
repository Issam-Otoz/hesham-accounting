package com.hesham.pos.feature.inventory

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
import coil3.compose.AsyncImage
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.ConfirmDialog
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemCardRoute(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onMovement: (Long) -> Unit,
    viewModel: ItemCardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    val item = uiState.item ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.item_card_title)) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ItemField(stringResource(R.string.item_field_name), item.name)
            ItemField(stringResource(R.string.item_field_code), item.code)
            item.partNumber?.let { ItemField(stringResource(R.string.item_field_part_number), it) }
            ItemField(stringResource(R.string.price_level_1), item.price1.formatUsd())
            ItemField(stringResource(R.string.price_level_2), item.price2.formatUsd())
            ItemField(stringResource(R.string.price_level_3), item.price3.formatUsd())
            ItemField(stringResource(R.string.item_field_avg_cost), item.avgCost.formatUsd())
            ItemField(stringResource(R.string.item_field_qty_remaining), item.qtyOnHand.formatQty())
            ItemField(
                stringResource(R.string.item_field_total_inventory_cost),
                (item.avgCost * item.qtyOnHand.toBigDecimal()).formatUsd(),
            )
            ItemField(
                stringResource(R.string.item_field_last_movement),
                item.lastMovementAt?.formatDate() ?: stringResource(R.string.date_not_available),
            )
            ItemField(stringResource(R.string.item_field_low_stock_threshold), "${item.lowStockThreshold}")

            item.imagePath?.let { path ->
                AsyncImage(model = File(path), contentDescription = null, modifier = Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.item_movement),
                    onClick = { onMovement(item.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_edit),
                    onClick = { onEdit(item.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDeleteConfirm = true },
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

@Composable
private fun ItemField(label: String, value: String) {
    Text("$label : $value")
}
