package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import com.hesham.pos.core.designsystem.theme.FieldBorder
import com.hesham.pos.core.ui.formatDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Tapping shows a calendar date-picker (designer note: "pressing the date button shows a calendar"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    date: Instant,
    onDateChange: (Instant) -> Unit,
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
        Text(date.formatDate(), style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Filled.DateRange, contentDescription = null)
    }

    if (showPicker) {
        // DatePickerState works in UTC-midnight millis for a calendar date, not an absolute instant;
        // converting via the device's zone keeps the dialog showing the correct local day near midnight.
        val localDate = date.atZone(ZoneId.systemDefault()).toLocalDate()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utcMillis ->
                        val pickedDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        // Today keeps the current time-of-day instead of truncating to midnight, so it still
                        // sorts after any other same-day document already recorded with a precise timestamp —
                        // otherwise a newly added cash-box deposit could sort before that day's earlier
                        // invoices and its row would show only its own amount instead of the running total,
                        // looking like it had subtracted from the cash box rather than added to it.
                        val newDate = if (pickedDate == LocalDate.now(ZoneId.systemDefault())) {
                            Instant.now()
                        } else {
                            pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
                        }
                        onDateChange(newDate)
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
