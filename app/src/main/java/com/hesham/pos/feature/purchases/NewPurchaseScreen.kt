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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.DatePickerField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import java.time.Instant

/** New purchase — Figma node 1:731. Single-line form: code autofills the item, then qty/cost/date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPurchaseScreen(
    uiState: NewPurchaseUiState,
    onBack: () -> Unit,
    onCodeChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onQtyChange: (String) -> Unit,
    onDateChange: (Instant) -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.purchase_new)) },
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
            LabeledField(label = stringResource(R.string.purchases_column_item_code)) {
                AppTextField(value = uiState.codeInput, onValueChange = onCodeChange, modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = uiState.matchedItem?.name ?: stringResource(R.string.purchase_item_not_found),
                style = MaterialTheme.typography.bodyMedium,
            )

            LabeledField(label = stringResource(R.string.purchase_price_hint)) {
                AppTextField(
                    value = uiState.priceInput,
                    onValueChange = onPriceChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LabeledField(label = stringResource(R.string.purchase_qty_hint)) {
                AppTextField(
                    value = uiState.qtyInput,
                    onValueChange = onQtyChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LabeledField(label = stringResource(R.string.purchases_column_date)) {
                DatePickerField(date = uiState.date, onDateChange = onDateChange, modifier = Modifier.fillMaxWidth())
            }

            PrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = onDone,
                enabled = uiState.canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}
