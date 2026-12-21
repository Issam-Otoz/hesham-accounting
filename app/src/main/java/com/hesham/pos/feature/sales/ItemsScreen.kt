package com.hesham.pos.feature.sales

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ItemEntity
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.QuantityStepper
import com.hesham.pos.core.ui.formatUsd
import java.io.File

// Figma node 1:106 (Items grid): the product image occupies most of the card's height — a tiny
// icon looked broken next to it, and items without a photo need the same-sized slot so the text
// column isn't laid out differently depending on whether a photo exists ("الحالي يلي ما في صور
// وتوضع الكتابات غير مناسب").
private val ItemImageWidth = 110.dp
private val ItemImageMinHeight = 140.dp
private val ItemFieldLabelWidth = 44.dp

// Both the price field and the qty stepper share this width (client: "راعي عدد المحارف بكل
// مكان" — mind the character count everywhere), wide enough for a 6-7 digit formatted price.
private val ItemPillWidth = 160.dp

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
            // navigationBarsPadding: this app draws edge-to-edge, and a custom bottomBar gets no
            // inset handling for free — on phones with the 3-button bar (and Samsung tablets'
            // taskbar) the total and the "انهاء" button were drawn underneath the system bar.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryButton(text = stringResource(R.string.items_grid_finish), onClick = onFinish)
                Column {
                    Text(stringResource(R.string.items_grid_total_label), style = MaterialTheme.typography.labelMedium)
                    Text(uiState.displayCartTotal, style = MaterialTheme.typography.titleMedium)
                    uiState.cartTotalSypEquivalent?.let {
                        Text(
                            stringResource(R.string.payment_syp_equivalent, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(uiState.itemsInSelectedCategory) { item ->
                ItemCartRow(
                    item = item,
                    qtyInput = uiState.qtyInputFor(item.id),
                    priceInput = uiState.priceInputFor(item),
                    sypEquivalent = uiState.sypEquivalentFor(item),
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
    sypEquivalent: String?,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onQtyChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        // Client: "كبر حجم الصورة لتحت بحيث تكون على قد الفراغ لتحت" — the image must run the full
        // height of the card, not stop at a fixed 140dp while the text column next to it keeps
        // going. The text column alone decides the card's height; the image is an overlay that
        // matches whatever that turns out to be (matchParentSize), so it can never be shorter.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ItemImageWidth + 12.dp)
                    .heightIn(min = ItemImageMinHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                item.partNumber?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                // Client: "مو واضح من الرقمين اي العدد واي السعر، اكتب جنب العدد (العدد) وجنب السعر
                // (السعر)" — each of the two numbers gets its name written right beside it.
                LabeledNumberRow(label = stringResource(R.string.items_field_price)) {
                    AppTextField(
                        value = priceInput,
                        onValueChange = onPriceChange,
                        numeric = true,
                        clearOnFocus = true,
                        shape = RoundedCornerShape(50),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                // SYP invoice: the price is still typed in dollars; its pounds value at the
                // invoice rate is shown right under it (client).
                sypEquivalent?.let {
                    Text(
                        stringResource(R.string.payment_syp_equivalent, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LabeledNumberRow(label = stringResource(R.string.items_field_qty)) {
                    QuantityStepper(
                        value = qtyInput,
                        onValueChange = onQtyChange,
                        onIncrement = onIncrement,
                        onDecrement = onDecrement,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Box(modifier = Modifier.matchParentSize()) {
                val imageModifier = Modifier
                    .align(Alignment.TopStart)
                    .width(ItemImageWidth)
                    .fillMaxHeight()
                // The stored path can name a file that isn't on this device (e.g. data restored
                // from another phone before photos were synced) — show the placeholder then,
                // rather than an empty slot.
                val imageFile = remember(item.imagePath) { item.imagePath?.let(::File)?.takeIf { it.exists() } }
                if (imageFile != null) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = imageModifier.clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    Box(
                        modifier = imageModifier.border(BorderStroke(1.dp, Color(0xFFB3B3B3)), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Inventory2, contentDescription = null)
                    }
                }
            }
        }
    }
}

/** "label | field" pair for the item card; the field is capped so it doesn't sprawl on a tablet. */
@Composable
private fun LabeledNumberRow(label: String, field: @Composable () -> Unit) {
    Row(
        modifier = Modifier.widthIn(max = ItemPillWidth + ItemFieldLabelWidth + 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.width(ItemFieldLabelWidth),
        )
        Box(modifier = Modifier.weight(1f)) { field() }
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
