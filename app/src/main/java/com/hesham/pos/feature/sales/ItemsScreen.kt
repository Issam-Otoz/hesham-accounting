package com.hesham.pos.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.ui.formatUsd
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemsScreen(
    uiState: NewInvoiceUiState,
    onBack: () -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onIncrementQty: (Long) -> Unit,
    onDecrementQty: (Long) -> Unit,
    onQtyChange: (Long, String) -> Unit,
    onPriceChange: (Long, String) -> Unit,
    onFinish: () -> Unit,
) {
    var showCategoryPicker by remember { mutableStateOf(false) }
    val selectedCategoryName = uiState.categories.firstOrNull { it.id == uiState.selectedCategoryId }?.name
        ?: stringResource(R.string.category_all)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextButton(onClick = { showCategoryPicker = true }) {
                        Text(selectedCategoryName, style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PrimaryButton(text = stringResource(R.string.items_grid_finish), onClick = onFinish)
                Column {
                    Text(stringResource(R.string.items_grid_total_label), style = MaterialTheme.typography.labelMedium)
                    Text(uiState.cartTotal.formatUsd(), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(uiState.itemsInSelectedCategory) { item ->
                ItemCartRow(
                    item = item,
                    qtyInput = uiState.qtyInputFor(item.id),
                    priceInput = uiState.priceInputFor(item),
                    onIncrement = { onIncrementQty(item.id) },
                    onDecrement = { onDecrementQty(item.id) },
                    onQtyChange = { onQtyChange(item.id, it) },
                    onPriceChange = { onPriceChange(item.id, it) },
                )
            }
        }
    }

    if (showCategoryPicker) {
        CategoryPickerDialog(
            categories = uiState.categories,
            onSelect = {
                onSelectCategory(it)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
        )
    }
}

@Composable
private fun ItemCartRow(
    item: ItemEntity,
    qtyInput: String,
    priceInput: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onQtyChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (item.imagePath != null) {
                AsyncImage(
                    model = File(item.imagePath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Icon(
                    Icons.Filled.Inventory2,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                item.partNumber?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = onIncrement) { Text("+") }
                        AppTextField(
                            value = qtyInput,
                            onValueChange = onQtyChange,
                            numeric = true,
                            modifier = Modifier
                                .width(64.dp)
                                .padding(horizontal = 8.dp),
                        )
                        OutlinedButton(onClick = onDecrement) { Text("-") }
                    }
                    AppTextField(
                        value = priceInput,
                        onValueChange = onPriceChange,
                        numeric = true,
                        modifier = Modifier.width(120.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPickerDialog(
    categories: List<com.hesham.pos.core.database.entities.CategoryEntity>,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = { Text(stringResource(R.string.category_picker_search_hint)) },
        text = {
            LazyColumn {
                item {
                    TextButton(onClick = { onSelect(null) }) { Text(stringResource(R.string.category_all)) }
                }
                items(categories) { category ->
                    TextButton(onClick = { onSelect(category.id) }) { Text(category.name) }
                }
            }
        },
    )
}
