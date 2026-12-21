package com.hesham.pos.feature.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.CategoryEntity
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.Pager
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd
import com.hesham.pos.core.ui.rememberIsExpandedWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListRoute(
    onBack: () -> Unit,
    onNewItem: () -> Unit,
    onItemClick: (Long) -> Unit,
    viewModel: ItemListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    ItemListScreen(
        uiState = uiState,
        onBack = onBack,
        onNewItem = onNewItem,
        onItemClick = onItemClick,
        onQueryChange = viewModel::onQueryChange,
        onCategoryFilterChange = viewModel::onCategoryFilterChange,
        onStockFilterChange = viewModel::onStockFilterChange,
        onNextPage = viewModel::onNextPage,
        onPreviousPage = viewModel::onPreviousPage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(
    uiState: ItemListUiState,
    onBack: () -> Unit,
    onNewItem: () -> Unit,
    onItemClick: (Long) -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryFilterChange: (Long?) -> Unit,
    onStockFilterChange: (StockFilter) -> Unit,
    onNextPage: () -> Unit,
    onPreviousPage: () -> Unit,
) {
    val isExpanded = rememberIsExpandedWidth()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_inventory)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PrimaryButton(text = stringResource(R.string.inventory_new_item), onClick = onNewItem)
                SearchField(
                    query = uiState.query,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(R.string.search_hint),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryFilterField(
                    categories = uiState.categories,
                    selectedId = uiState.selectedCategoryId,
                    onSelect = onCategoryFilterChange,
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(StockFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.stockFilter == filter,
                        onClick = { onStockFilterChange(filter) },
                        label = { Text(stringResource(stockFilterLabel(filter))) },
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).padding(top = 16.dp)) {
                if (isExpanded) {
                    ItemTable(
                        rows = uiState.pageRows,
                        categoryNames = uiState.categoryNames,
                        onRowClick = { onItemClick(it.id) },
                    )
                } else {
                    ItemList(rows = uiState.pageRows, onRowClick = { onItemClick(it.id) })
                }
            }

            Pager(
                rangeLabel = uiState.rangeLabel,
                onPrevious = onPreviousPage,
                onNext = onNextPage,
                hasPrevious = uiState.hasPrevious,
                hasNext = uiState.hasNext,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ItemTable(rows: List<ItemEntity>, categoryNames: Map<Long, String>, onRowClick: (ItemEntity) -> Unit) {
    val columns = listOf(
        TableColumn<ItemEntity>(stringResource(R.string.items_column_number), minWidth = 56.dp) { Text("${rows.indexOf(it) + 1}") },
        TableColumn(stringResource(R.string.items_column_code)) { Text(it.code) },
        TableColumn(stringResource(R.string.items_column_name), minWidth = 140.dp) { Text(it.name) },
        TableColumn(stringResource(R.string.items_column_part_number)) { Text(it.partNumber.orEmpty()) },
        TableColumn(stringResource(R.string.items_column_category)) { Text(categoryNames[it.categoryId].orEmpty()) },
        TableColumn(stringResource(R.string.items_column_avg_cost)) { Text(it.avgCost.formatUsd()) },
        TableColumn(stringResource(R.string.items_column_qty)) { Text(it.qtyOnHand.formatQty()) },
        TableColumn(stringResource(R.string.items_column_total)) { Text((it.avgCost * it.qtyOnHand.toBigDecimal()).formatUsd()) },
        TableColumn(stringResource(R.string.items_column_last_movement)) {
            Text(it.lastMovementAt?.formatDate() ?: stringResource(R.string.date_not_available))
        },
        TableColumn(stringResource(R.string.price_level_1)) { Text(it.price1.formatUsd()) },
        TableColumn(stringResource(R.string.price_level_2)) { Text(it.price2.formatUsd()) },
        TableColumn(stringResource(R.string.price_level_3)) { Text(it.price3.formatUsd()) },
    )
    DataTable(columns = columns, rows = rows, horizontalScroll = true, onRowClick = onRowClick)
}

@Composable
private fun ItemList(rows: List<ItemEntity>, onRowClick: (ItemEntity) -> Unit) {
    LazyColumn {
        items(rows) { item ->
            ListItem(
                headlineContent = { Text(item.name) },
                supportingContent = { Text("${item.code} · ${item.qtyOnHand.formatQty()}") },
                trailingContent = { Text(item.avgCost.formatUsd()) },
                modifier = Modifier.fillMaxWidth().clickable { onRowClick(item) },
            )
        }
    }
}

private fun stockFilterLabel(filter: StockFilter): Int = when (filter) {
    StockFilter.ALL -> R.string.report_filter_all
    StockFilter.IN_STOCK -> R.string.stock_filter_in_stock
    StockFilter.OUT_OF_STOCK -> R.string.stock_filter_out_of_stock
    StockFilter.LOW_STOCK -> R.string.stock_filter_low_stock
}

@Composable
private fun CategoryFilterField(categories: List<CategoryEntity>, selectedId: Long?, onSelect: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == selectedId }?.name ?: stringResource(R.string.report_filter_all)

    Column {
        FilterChip(
            selected = selectedId != null,
            onClick = { expanded = true },
            label = { Text("${stringResource(R.string.items_column_category)}: $selectedName") },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.report_filter_all)) },
                onClick = { onSelect(null); expanded = false },
            )
            categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.name) },
                    onClick = { onSelect(category.id); expanded = false },
                )
            }
        }
    }
}
