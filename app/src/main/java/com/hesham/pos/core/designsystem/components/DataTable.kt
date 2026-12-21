package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hesham.pos.core.designsystem.theme.LabelPillBackground

/**
 * Column definition for [DataTable]: [weight] controls relative width when the table isn't
 * horizontally scrolling, matching the Figma tables (Customers, Items) where every column is a
 * roughly even vertical slice. [minWidth] is used instead when [DataTable.horizontalScroll] is true
 * (weight-based flex sizing doesn't work inside a scrollable, unbounded-width row).
 */
data class TableColumn<T>(
    val header: String,
    val weight: Float = 1f,
    val minWidth: Dp = 110.dp,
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
 *
 * [horizontalScroll] — client feedback ("بعد الاعمدة عن بعض يعني اعملها سكرول"): a table with many
 * columns (e.g. Inventory's 12) stretched every column to fill the screen width evenly, leaving huge
 * gaps around narrow values like a row number. When true, columns size to their own [TableColumn.minWidth]
 * instead of flexing, and the header + every row share one [rememberScrollState] so they scroll
 * horizontally in lockstep.
 */
@Composable
fun <T> DataTable(
    columns: List<TableColumn<T>>,
    rows: List<T>,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    horizontalScroll: Boolean = false,
    onRowClick: (T) -> Unit = {},
    // Client: "بجداول التقارير بده يكون دائماً بسفل الصفحة جمع للأعمدة" — one value per column,
    // pinned below the scrollable rows (not inside the LazyColumn, so it never scrolls away).
    footerValues: List<String>? = null,
) {
    val hScrollState = rememberScrollState()
    androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (horizontalScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                .background(LabelPillBackground)
                .padding(vertical = 10.dp),
        ) {
            columns.forEach { column ->
                TableCell(column = column, horizontalScroll = horizontalScroll) {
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
            // Only constrained when a footer is present — otherwise unchanged from before (the
            // LazyColumn fills whatever bounded height the caller gives the whole DataTable).
            LazyColumn(modifier = if (footerValues != null) Modifier.weight(1f, fill = false) else Modifier) {
                items(rows) { row -> TableRow(columns, row, onRowClick, horizontalScroll, hScrollState) }
            }
        } else {
            androidx.compose.foundation.layout.Column {
                rows.forEach { row -> TableRow(columns, row, onRowClick, horizontalScroll, hScrollState) }
            }
        }
        if (footerValues != null) {
            HorizontalDivider(color = Color(0xFFE5E7EB))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (horizontalScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
                    .background(LabelPillBackground)
                    .padding(vertical = 10.dp),
            ) {
                columns.forEachIndexed { index, column ->
                    TableCell(column = column, horizontalScroll = horizontalScroll) {
                        Text(
                            text = footerValues.getOrElse(index) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> TableRow(
    columns: List<TableColumn<T>>,
    row: T,
    onRowClick: (T) -> Unit,
    horizontalScroll: Boolean,
    hScrollState: androidx.compose.foundation.ScrollState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (horizontalScroll) Modifier.horizontalScroll(hScrollState) else Modifier)
            .clickable { onRowClick(row) }
            .padding(vertical = 10.dp),
    ) {
        columns.forEach { column ->
            TableCell(column = column, horizontalScroll = horizontalScroll) { column.content(row) }
        }
    }
    HorizontalDivider(color = Color(0xFFE5E7EB))
}

@Composable
private fun <T> RowScope.TableCell(column: TableColumn<T>, horizontalScroll: Boolean, content: @Composable () -> Unit) {
    Box(
        modifier = (
            if (horizontalScroll) {
                Modifier.width(column.minWidth)
            } else {
                Modifier.weight(column.weight).fillMaxWidth()
            }
        )
            // Client: "خلي مسافة بين المحارف والعمود" — every table in the app had cell text
            // touching the column boundary/divider with no breathing room.
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
