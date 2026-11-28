package com.hesham.pos.feature.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.theme.FieldBorder
import com.hesham.pos.core.ui.formatDate
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Read-only field showing the current filter value (or the "all" placeholder) with a clear action. */
@Composable
fun PickerValueField(
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .border(BorderStroke(2.dp, FieldBorder), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(value ?: placeholder, style = MaterialTheme.typography.bodyMedium)
        if (value != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Clear, contentDescription = null)
            }
        }
    }
}

@Composable
fun <T> SearchPickerDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) { items.filter { label(it).contains(query, ignoreCase = true) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = { Text(title) },
        text = {
            Column {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.search_hint),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.padding(top = 8.dp)) {
                    items(filtered) { entry ->
                        ListItem(
                            headlineContent = { Text(label(entry)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(entry) },
                        )
                    }
                }
            }
        },
    )
}

/** Like [com.hesham.pos.core.designsystem.components.DatePickerField], but nullable with a clear action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionalDatePickerField(
    date: Instant?,
    onDateChange: (Instant?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .border(BorderStroke(2.dp, FieldBorder), RoundedCornerShape(12.dp))
            .clickable { showPicker = true }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(date?.formatDate() ?: stringResource(R.string.report_filter_all), style = MaterialTheme.typography.bodyMedium)
        if (date != null) {
            IconButton(onClick = { onDateChange(null) }) {
                Icon(Icons.Filled.Clear, contentDescription = null)
            }
        }
    }

    if (showPicker) {
        // Same UTC-midnight-vs-local-date conversion as DatePickerField (Phase 4 bug fix).
        val localDate = (date ?: Instant.now()).atZone(ZoneId.systemDefault()).toLocalDate()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utcMillis ->
                        val pickedDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateChange(pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant())
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
