package com.hesham.pos.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    uiState: NewInvoiceUiState,
    onBack: () -> Unit,
    onCashUsdButton: () -> Unit,
    onCashUsdChange: (String) -> Unit,
    onConversionRateChange: (String) -> Unit,
    onCashSypButton: () -> Unit,
    onCashSypChange: (String) -> Unit,
    onDebtButton: () -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.payment_title)) },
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
            Text(stringResource(R.string.payment_choose_method), style = MaterialTheme.typography.titleMedium)

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_cash_usd),
                onButtonClick = onCashUsdButton,
            ) {
                AppTextField(
                    value = uiState.cashUsdInput,
                    onValueChange = onCashUsdChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_conversion_rate),
                onButtonClick = {},
            ) {
                AppTextField(
                    value = uiState.conversionRateInput,
                    onValueChange = onConversionRateChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_cash_syp),
                onButtonClick = onCashSypButton,
            ) {
                AppTextField(
                    value = uiState.cashSypInput,
                    onValueChange = onCashSypChange,
                    enabled = uiState.isSypEditable,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_debt),
                onButtonClick = onDebtButton,
            ) {
                AppTextField(
                    value = uiState.debtUsd.formatUsd(),
                    onValueChange = {},
                    readOnly = true,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                "${stringResource(R.string.invoice_detail_total_usd)} : ${uiState.cartTotal.formatUsd()}",
                style = MaterialTheme.typography.titleMedium,
            )

            PrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun PaymentRow(
    buttonLabel: String,
    onButtonClick: () -> Unit,
    field: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrimaryButton(text = buttonLabel, onClick = onButtonClick, modifier = Modifier.width(136.dp))
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { field() }
    }
}
