package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

/** Wide multi-column table used for Customers/Items on Expanded (tablet) width. */
@Composable
fun <T> DataTable(
    columns: List<TableColumn<T>>,
    rows: List<T>,
    modifier: Modifier = Modifier,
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
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(color = Color(0xFFE5E7EB))
        LazyColumn {
            items(rows) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable { onRowClick(row) },
                ) {
                    columns.forEach { column ->
                        TableCell(weight = column.weight) { column.content(row) }
                    }
                }
                HorizontalDivider(color = Color(0xFFE5E7EB))
            }
        }
    }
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
