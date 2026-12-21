package com.hesham.pos.feature.sales

import androidx.compose.runtime.remember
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Card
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.QuantityStepper
import com.hesham.pos.core.ui.formatUsd
import java.io.File

// Matches ItemsScreen's ItemImageWidth/Height (Figma node 1:106's sibling cart screen): the
// client's follow-up Figma reference for this screen ("مثل هيك") shows the same large product
// image, plus the previously-chosen price displayed prominently next to the qty stepper
// ("بده يكون موجود السعر يلي انا اخترته قبل" — the price I already picked needs to be here).
// Same reasoning as ItemsScreen's ItemPillWidth for the stepper width (client: "راعي عدد
// المحارف بكل مكان" — mind the character count everywhere): the old 64.dp qty field clipped a
// 3-digit quantity.
private val CartImageWidth = 90.dp
private val CartImageMinHeight = 110.dp
private val CartPillWidth = 120.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    uiState: NewInvoiceUiState,
    onBack: () -> Unit,
    onIncrementQty: (Long) -> Unit,
    onDecrementQty: (Long) -> Unit,
    onQtyChange: (Long, String) -> Unit,
    onRemove: (Long) -> Unit,
    onPay: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cart_title)) },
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
                    .navigationBarsPadding() // see ItemsScreen's bottomBar
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                PrimaryButton(text = stringResource(R.string.cart_pay_button), onClick = onPay)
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
            items(uiState.cartReviewLines, key = { it.item.id }) { line ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    // Same full-card-height image as ItemsScreen's card (see the comment there).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        Box(modifier = Modifier.matchParentSize()) {
                            val imageModifier = Modifier
                                .align(Alignment.TopStart)
                                .width(CartImageWidth)
                                .fillMaxHeight()
                            val imageFile = remember(line.item.imagePath) {
                                line.item.imagePath?.let(::File)?.takeIf { it.exists() }
                            }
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = CartImageWidth + 12.dp)
                                .heightIn(min = CartImageMinHeight),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(line.item.name, style = MaterialTheme.typography.bodyMedium)
                                    line.item.partNumber?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(onClick = { onRemove(line.item.id) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_delete))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, alignment = Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuantityStepper(
                                    value = uiState.qtyInputFor(line.item.id),
                                    onValueChange = { onQtyChange(line.item.id, it) },
                                    onIncrement = { onIncrementQty(line.item.id) },
                                    onDecrement = { onDecrementQty(line.item.id) },
                                    modifier = Modifier.width(CartPillWidth),
                                )
                                Text(
                                    uiState.displayUnitPrice(line),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            uiState.sypEquivalentFor(line.item)?.let {
                                Text(
                                    stringResource(R.string.payment_syp_equivalent, it),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.End),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
