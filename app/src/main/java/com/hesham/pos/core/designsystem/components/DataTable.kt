package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hesham.pos.core.designsystem.theme.LabelPillBackground

/**
 * Column definition for [DataTable]: [weight] controls relative width, matching the
 * Figma tables (Customers, Items) where every column is a roughly even vertical slice.
 */
data class TableColumn<T>(
    val header: String,
    val weight: Float = 1f,
    val content: @Composable (T) -> Unit,
)

/**
 * Wide multi-column table used for Customers/Items on Expanded (tablet) width.
 *
 * [scrollable] defaults to true (rows render in a [LazyColumn], so the table needs a bounded-height
 * parent, e.g. `Modifier.weight(1f)` in a non-scrolling Column). Pass false when the table is nested
 * inside a screen that already scrolls as a whole (e.g. `Column(Modifier.verticalScroll(...))`) —
 * a [LazyColumn] there would otherwise crash with "measured with an infinity maximum height
 * constraints," so rows render in a plain [androidx.compose.foundation.layout.Column] instead.
 */
@Composable
fun <T> DataTable(
    columns: List<TableColumn<T>>,
    rows: List<T>,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    onRowClick: (T) -> Unit = {},
) {
    androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabelPillBackground)
                .padding(vertical = 10.dp),
        ) {
            columns.forEach { column ->
                TableCell(weight = column.weight) {
                    Text(
                        text = column.header,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(color = Color(0xFFE5E7EB))
        if (scrollable) {
            LazyColumn {
                items(rows) { row -> TableRow(columns, row, onRowClick) }
            }
        } else {
            androidx.compose.foundation.layout.Column {
                rows.forEach { row -> TableRow(columns, row, onRowClick) }
            }
        }
    }
}

@Composable
private fun <T> TableRow(columns: List<TableColumn<T>>, row: T, onRowClick: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick(row) }
            .padding(vertical = 10.dp),
    ) {
        columns.forEach { column ->
            TableCell(weight = column.weight) { column.content(row) }
        }
    }
    HorizontalDivider(color = Color(0xFFE5E7EB))
}

@Composable
private fun RowScope.TableCell(weight: Float, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.weight(weight).fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
