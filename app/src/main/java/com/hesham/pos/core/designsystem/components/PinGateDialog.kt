package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R

/**
 * Admin PIN gate for Purchases/Inventory/Customers/Reports/Settings (Home module designer note).
 * Shown before navigating to any of those five destinations once a PIN has been set — see
 * AppNavHost's onNavigate wiring, which skips this entirely while no PIN exists yet (otherwise
 * Settings itself, where the PIN is first set, would be unreachable).
 */
@Composable
fun PinGateDialog(
    onVerify: (pin: String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_gate_title)) },
        text = {
            Column {
                AppTextField(
                    value = pin,
                    onValueChange = { pin = it; showError = false },
                    password = true,
                )
                if (showError) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.pin_gate_error), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (onVerify(pin)) onSuccess() else showError = true
            }) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
