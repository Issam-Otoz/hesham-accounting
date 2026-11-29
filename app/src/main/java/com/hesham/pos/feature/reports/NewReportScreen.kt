package com.hesham.pos.feature.reports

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PickerValueField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchPickerDialog
import java.time.Instant

/** New report — shared across Sales/Profit/Inventory (identical filter form per the file's text dump). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewReportScreen(
    uiState: NewReportUiState,
    onBack: () -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onSelectItem: (ItemEntity?) -> Unit,
    onSelectCategory: (CategoryEntity?) -> Unit,
    onStartDateChange: (Instant?) -> Unit,
    onEndDateChange: (Instant?) -> Unit,
    onDone: () -> Unit,
) {
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showItemPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_new_title)) },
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
            if (uiState.showCustomerFilter) {
                LabeledField(label = stringResource(R.string.customer_field_name)) {
                    PickerValueField(
                        value = uiState.selectedCustomer?.name,
                        placeholder = stringResource(R.string.report_filter_all),
                        onClick = { showCustomerPicker = true },
                        onClear = { onSelectCustomer(null) },
                    )
                }
            }
            LabeledField(label = stringResource(R.string.purchases_column_item)) {
                PickerValueField(
                    value = uiState.selectedItem?.name,
                    placeholder = stringResource(R.string.report_filter_all),
                    onClick = { showItemPicker = true },
                    onClear = { onSelectItem(null) },
                )
            }
            LabeledField(label = stringResource(R.string.items_column_category)) {
                PickerValueField(
                    value = uiState.selectedCategory?.name,
                    placeholder = stringResource(R.string.report_filter_all),
                    onClick = { showCategoryPicker = true },
                    onClear = { onSelectCategory(null) },
                )
            }
            LabeledField(label = stringResource(R.string.report_start_date)) {
                OptionalDatePickerField(
                    date = uiState.startDate,
                    onDateChange = onStartDateChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LabeledField(label = stringResource(R.string.report_end_date)) {
                OptionalDatePickerField(
                    date = uiState.endDate,
                    onDateChange = onEndDateChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }

    if (showCustomerPicker) {
        SearchPickerDialog(
            title = stringResource(R.string.customer_field_name),
            items = uiState.customers,
            label = { it.name },
            onSelect = { onSelectCustomer(it); showCustomerPicker = false },
            onDismiss = { showCustomerPicker = false },
        )
    }
    if (showItemPicker) {
        SearchPickerDialog(
            title = stringResource(R.string.purchases_column_item),
            items = uiState.items,
            label = { it.name },
            onSelect = { onSelectItem(it); showItemPicker = false },
            onDismiss = { showItemPicker = false },
        )
    }
    if (showCategoryPicker) {
        SearchPickerDialog(
            title = stringResource(R.string.items_column_category),
            items = uiState.categories,
            label = { it.name },
            onSelect = { onSelectCategory(it); showCategoryPicker = false },
            onDismiss = { showCategoryPicker = false },
        )
    }
}
