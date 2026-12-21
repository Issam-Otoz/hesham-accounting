package com.hesham.pos.feature.receipts

import androidx.compose.material3.MaterialTheme
import com.hesham.pos.core.ui.formatUsd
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.ReadOnlyValuePill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptEditRoute(
    onBack: () -> Unit,
    viewModel: ReceiptEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.receipt_edit_title)) },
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
            LabeledField(label = stringResource(R.string.receipt_detail_customer_label)) {
                ReadOnlyValuePill(uiState.customerName)
            }
            if (!uiState.isSypMode) {
                LabeledField(label = stringResource(R.string.payment_cash_usd)) {
                    AppTextField(
                        value = uiState.amountInput,
                        onValueChange = viewModel::onAmountChange,
                        numeric = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            LabeledField(label = stringResource(R.string.payment_conversion_rate)) {
                AppTextField(
                    value = uiState.conversionRateInput,
                    onValueChange = viewModel::onConversionRateChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(R.string.payment_cash_syp)) {
                // Same field rules as New Receipt (dollar value in dollar mode, pounds in pounds mode).
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppTextField(
                        value = uiState.sypAmountInput,
                        onValueChange = viewModel::onSypAmountChange,
                        enabled = uiState.isSypEnabled,
                        numeric = true,
                        placeholder = stringResource(
                            if (uiState.isSypMode) R.string.payment_cash_syp_hint_syp else R.string.payment_cash_syp_hint,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    uiState.sypEquivalent?.let {
                        Text(
                            stringResource(R.string.payment_syp_equivalent, it.formatUsd()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = viewModel::onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}
