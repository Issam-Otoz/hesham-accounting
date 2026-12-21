package com.hesham.pos.feature.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.ImagePicker
import com.hesham.pos.core.designsystem.components.LabelPill
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.ReadOnlyValuePill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditRoute(
    onBack: () -> Unit,
    onNewCategory: () -> Unit,
    onEditCategory: (Long) -> Unit,
    viewModel: ItemEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (uiState.isEditing) R.string.inventory_edit_item else R.string.inventory_new_item))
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
            LabeledField(label = stringResource(R.string.item_field_code)) {
                if (uiState.isEditing) {
                    ReadOnlyValuePill(uiState.code)
                } else {
                    AppTextField(value = uiState.code, onValueChange = viewModel::onCodeChange, modifier = Modifier.fillMaxWidth())
                    if (uiState.codeError) {
                        Text(stringResource(R.string.item_field_code_error), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            LabeledField(label = stringResource(R.string.item_field_name)) {
                AppTextField(value = uiState.name, onValueChange = viewModel::onNameChange, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.item_field_part_number)) {
                AppTextField(value = uiState.partNumber, onValueChange = viewModel::onPartNumberChange, modifier = Modifier.fillMaxWidth())
            }

            CategoryField(
                label = stringResource(R.string.item_field_category),
                categories = categories,
                selectedId = uiState.categoryId,
                onSelect = viewModel::onCategoryChange,
                onAddNew = onNewCategory,
                onEdit = onEditCategory,
            )

            LabeledField(label = stringResource(R.string.item_field_avg_cost)) {
                AppTextField(value = uiState.avgCost, onValueChange = viewModel::onAvgCostChange, numeric = true, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.item_field_opening_qty)) {
                AppTextField(value = uiState.openingQty, onValueChange = viewModel::onOpeningQtyChange, numeric = true, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.item_field_low_stock_threshold)) {
                AppTextField(value = uiState.lowStockThreshold, onValueChange = viewModel::onLowStockThresholdChange, numeric = true, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.price_level_1)) {
                AppTextField(value = uiState.price1, onValueChange = viewModel::onPrice1Change, numeric = true, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.price_level_2)) {
                AppTextField(value = uiState.price2, onValueChange = viewModel::onPrice2Change, numeric = true, modifier = Modifier.fillMaxWidth())
            }
            LabeledField(label = stringResource(R.string.price_level_3)) {
                AppTextField(value = uiState.price3, onValueChange = viewModel::onPrice3Change, numeric = true, modifier = Modifier.fillMaxWidth())
            }

            ImagePicker(
                imagePath = uiState.imagePath,
                onImagePicked = viewModel::onImagePicked,
                modifier = Modifier.fillMaxWidth(),
            )

            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = viewModel::onSave,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun CategoryField(
    label: String,
    categories: List<com.hesham.pos.core.database.entities.CategoryEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onAddNew: () -> Unit,
    onEdit: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == selectedId }?.name.orEmpty()

    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onAddNew) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.category_add_new))
        }
        Box(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clickable { expanded = true },
            ) {
                ReadOnlyValuePill(selectedName.ifEmpty { "—" })
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.name) },
                        onClick = {
                            onSelect(category.id)
                            expanded = false
                        },
                        // Client: "بدي اقدر عدل صنف قديم اسمه او صورته" — edit an existing
                        // category's name/image from the same picker it's selected from.
                        trailingIcon = {
                            IconButton(onClick = {
                                expanded = false
                                onEdit(category.id)
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.category_edit_action))
                            }
                        },
                    )
                }
            }
        }
        LabelPill(label, modifier = Modifier.width(110.dp))
    }
}
