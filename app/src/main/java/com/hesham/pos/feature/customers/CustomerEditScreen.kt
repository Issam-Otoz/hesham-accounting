package com.hesham.pos.feature.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.ReadOnlyValuePill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerEditRoute(
    onBack: () -> Unit,
    viewModel: CustomerEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (uiState.isEditing) R.string.customers_edit else R.string.customers_new),
                    )
                },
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
            LabeledField(label = stringResource(R.string.customer_field_name)) {
                AppTextField(value = uiState.name, onValueChange = viewModel::onNameChange, modifier = Modifier.fillMaxWidth())
            }

            LabeledField(label = stringResource(R.string.customers_column_code)) {
                if (uiState.isEditing) {
                    ReadOnlyValuePill(uiState.code)
                } else {
                    AppTextField(value = uiState.code, onValueChange = viewModel::onCodeChange, modifier = Modifier.fillMaxWidth())
                    if (uiState.codeError) {
                        Text(stringResource(R.string.customer_field_code_error), color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            LabeledField(label = stringResource(R.string.customer_field_phone)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        value = uiState.phoneCountryCode,
                        onValueChange = viewModel::onPhoneCountryCodeChange,
                        numeric = true,
                        groupThousands = false,
                        modifier = Modifier.width(90.dp),
                    )
                    AppTextField(
                        value = uiState.phone,
                        onValueChange = viewModel::onPhoneChange,
                        numeric = true,
                        groupThousands = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            LabeledField(label = stringResource(R.string.customer_field_address)) {
                AppTextField(value = uiState.address, onValueChange = viewModel::onAddressChange, modifier = Modifier.fillMaxWidth())
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.customer_field_level))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { level ->
                        FilterChip(
                            selected = uiState.priceLevel == level,
                            onClick = { viewModel.onPriceLevelChange(level) },
                            label = { Text(levelLabel(level)) },
                        )
                    }
                }
            }

            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = viewModel::onSave,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
    }
}
