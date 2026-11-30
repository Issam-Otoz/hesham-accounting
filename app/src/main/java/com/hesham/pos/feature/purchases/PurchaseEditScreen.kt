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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.DatePickerField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.ReadOnlyValuePill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseEditRoute(
    onBack: () -> Unit,
    viewModel: PurchaseEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.purchase_edit_title)) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LabeledField(label = stringResource(R.string.purchases_column_item)) {
                ReadOnlyValuePill("${uiState.itemName} (${uiState.itemCode})")
            }
            LabeledField(label = stringResource(R.string.purchase_price_hint)) {
                AppTextField(
                    value = uiState.priceInput,
                    onValueChange = viewModel::onPriceChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(R.string.purchase_qty_hint)) {
                AppTextField(
                    value = uiState.qtyInput,
                    onValueChange = viewModel::onQtyChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(R.string.purchases_column_date)) {
                DatePickerField(date = uiState.date, onDateChange = viewModel::onDateChange, modifier = Modifier.fillMaxWidth())
            }

            if (!uiState.isLatest) {
                Text(
                    text = stringResource(R.string.purchase_not_latest_warning),
                    color = MaterialTheme.colorScheme.error,
                )
            }

            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = viewModel::onSave,
                enabled = uiState.isLatest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}
