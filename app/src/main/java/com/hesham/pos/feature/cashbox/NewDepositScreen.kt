package com.hesham.pos.feature.cashbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

/** New deposit — Figma's "حركة جديدة". Reference # is optional free text; amount and date are required. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDepositScreen(
    uiState: NewDepositUiState,
    onBack: () -> Unit,
    onReferenceNumberChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDirectionChange: (CashBoxDirection) -> Unit,
    onDateChange: (Instant) -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_deposit_title)) },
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
            LabeledField(label = stringResource(R.string.new_deposit_reference_number)) {
                AppTextField(value = uiState.referenceNumberInput, onValueChange = onReferenceNumberChange, modifier = Modifier.fillMaxWidth())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = uiState.direction == CashBoxDirection.IN,
                    onClick = { onDirectionChange(CashBoxDirection.IN) },
                    label = { Text(stringResource(R.string.cash_box_direction_in)) },
                )
                FilterChip(
                    selected = uiState.direction == CashBoxDirection.OUT,
                    onClick = { onDirectionChange(CashBoxDirection.OUT) },
                    label = { Text(stringResource(R.string.cash_box_direction_out)) },
                )
            }

            LabeledField(label = stringResource(R.string.new_deposit_date)) {
                DatePickerField(date = uiState.date, onDateChange = onDateChange, modifier = Modifier.fillMaxWidth())
            }

            LabeledField(label = stringResource(R.string.new_deposit_amount)) {
                AppTextField(
                    value = uiState.amountInput,
                    onValueChange = onAmountChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
