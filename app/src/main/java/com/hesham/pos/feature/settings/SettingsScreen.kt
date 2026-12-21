package com.hesham.pos.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShieldMoon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.backup.BackupManager
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.ConfirmDialog
import com.hesham.pos.core.designsystem.components.PickerValueField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchPickerDialog
import com.hesham.pos.core.designsystem.theme.BrandBlue
import com.hesham.pos.core.designsystem.theme.Danger
import com.hesham.pos.core.designsystem.theme.LabelPillBackground
import com.hesham.pos.core.locale.AppLanguage
import com.hesham.pos.core.locale.LocaleManager
import com.hesham.pos.core.settings.PrinterCandidate
import com.hesham.pos.core.settings.PrinterDiscovery
import kotlinx.coroutines.launch

/**
 * Settings — Figma node 1:1561 (+ variants 11:826/11:949/11:1230). "مزامنة" (sync) is a manual,
 * whole-database push/pull to one shared Firebase Storage blob (client's explicit request, §7h of
 * docs/PLAN.md) — not automatic, not per-record merge. Push hard-overwrites the server copy; pull
 * hard-overwrites this device's data. The user is responsible for not clobbering newer data either way.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage = remember { LocaleManager.current() }

    var showPrinterPicker by remember { mutableStateOf(false) }
    var printerCandidates by remember { mutableStateOf<List<PrinterCandidate>>(emptyList()) }
    var isScanningPrinters by remember { mutableStateOf(false) }
    var printerScanJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Client: "البرنامج ما عم يشوف الطابة، لازم يبحث عن اجهزة الطابعة بالبلوتوث" — cheap thermal
    // printers are often not pre-paired via system Bluetooth settings, so opening this picker must
    // trigger a real scan (PrinterDiscovery.scanBluetooth), not just list already-bonded devices.
    fun startPrinterScan() {
        printerCandidates = PrinterDiscovery.listCandidates(context)
        showPrinterPicker = true
        isScanningPrinters = true
        printerScanJob = scope.launch {
            PrinterDiscovery.scanBluetooth(context).collect { found ->
                if (printerCandidates.none { it.address == found.address }) {
                    printerCandidates = printerCandidates + found
                }
            }
            isScanningPrinters = false
        }
    }

    val bluetoothPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) startPrinterScan()
    }

    fun openPrinterPicker() {
        val hasBluetoothPermissions = bluetoothPermissions.all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        if (hasBluetoothPermissions) {
            startPrinterScan()
        } else {
            bluetoothPermissionLauncher.launch(bluetoothPermissions)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.exportBackup(context, uri)
                val messageRes = if (result.isSuccess) R.string.settings_export_success else R.string.settings_export_failed
                Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_LONG).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = viewModel.importBackup(context, uri)
                if (result.isSuccess) {
                    BackupManager.restartApp(context)
                } else {
                    Toast.makeText(context, context.getString(R.string.settings_import_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LaunchedEffect(uiState.cleared) {
        if (uiState.cleared) {
            Toast.makeText(context, context.getString(R.string.settings_data_cleared), Toast.LENGTH_LONG).show()
        }
    }

    var showPushConfirm by remember { mutableStateOf(false) }
    var showPullConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    fun pushToFirebase() {
        scope.launch {
            val result = viewModel.pushToFirebase(context)
            val messageRes = if (result.isSuccess) R.string.settings_sync_push_success else R.string.settings_sync_push_failed
            Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_LONG).show()
        }
    }

    fun pullFromFirebase() {
        scope.launch {
            val result = viewModel.pullFromFirebase(context)
            if (result.isSuccess) {
                BackupManager.restartApp(context)
            } else {
                Toast.makeText(context, context.getString(R.string.settings_sync_pull_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection {
                SettingsToggleRow(
                    label = stringResource(R.string.settings_printer),
                    icon = Icons.Filled.Print,
                    checked = uiState.printerEnabled,
                    onCheckedChange = viewModel::setPrinterEnabled,
                )
                SettingsToggleRow(
                    label = stringResource(if (uiState.printAsInvoiceFormat) R.string.settings_print_format_invoice else R.string.settings_print_format_receipt),
                    icon = if (uiState.printAsInvoiceFormat) Icons.Filled.Description else Icons.Filled.Receipt,
                    checked = uiState.printAsInvoiceFormat,
                    onCheckedChange = viewModel::setPrintFormat,
                )
                PickerValueField(
                    value = uiState.selectedPrinter?.label,
                    placeholder = stringResource(R.string.settings_select_printer_placeholder),
                    onClick = { openPrinterPicker() },
                    onClear = {},
                )
            }

            SettingsSection {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.ShieldMoon, contentDescription = null)
                    Text(stringResource(R.string.settings_admin_password), style = MaterialTheme.typography.titleMedium)
                }
                if (uiState.isPinSet) {
                    AppTextField(
                        value = uiState.oldPassword,
                        onValueChange = viewModel::onOldPasswordChange,
                        password = true,
                        placeholder = stringResource(R.string.settings_old_password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AppTextField(
                    value = uiState.newPassword,
                    onValueChange = viewModel::onNewPasswordChange,
                    password = true,
                    placeholder = stringResource(R.string.settings_new_password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (uiState.isPinSet) {
                    Text(
                        stringResource(R.string.settings_password_clear_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (uiState.passwordJustSet) {
                    Text(stringResource(R.string.settings_password_set), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (uiState.passwordCleared) {
                    Text(stringResource(R.string.settings_password_cleared), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (uiState.passwordError) {
                    Text(stringResource(R.string.pin_gate_error), color = MaterialTheme.colorScheme.error)
                }
                PrimaryButton(
                    text = stringResource(R.string.action_set),
                    onClick = viewModel::confirmPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SettingsActionRow(
                label = stringResource(R.string.settings_export),
                icon = Icons.Filled.FileUpload,
                onClick = { exportLauncher.launch("ckc-backup.zip") },
            )
            SettingsActionRow(
                label = stringResource(R.string.settings_import),
                icon = Icons.Filled.FileDownload,
                onClick = { importLauncher.launch(arrayOf("*/*")) },
            )

            SettingsSection {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.LayersClear, contentDescription = null)
                    Text(stringResource(R.string.settings_clear_all_data), style = MaterialTheme.typography.titleMedium)
                }
                AppTextField(
                    value = uiState.clearAllPassword,
                    onValueChange = viewModel::onClearAllPasswordChange,
                    password = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (uiState.clearAllError) {
                    Text(stringResource(R.string.pin_gate_error), color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = { showClearAllConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Danger),
                ) {
                    Text(stringResource(R.string.action_clear))
                }
            }

            SettingsSection {
                Text(stringResource(R.string.settings_sync_title), style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { showPushConfirm = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null)
                        Text(stringResource(R.string.settings_sync_push), modifier = Modifier.padding(start = 8.dp))
                    }
                    Button(
                        onClick = { showPullConfirm = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                        Text(stringResource(R.string.settings_sync_pull), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            SettingsSection {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = currentLanguage == AppLanguage.ARABIC,
                        onClick = { LocaleManager.set(AppLanguage.ARABIC) },
                        label = { Text(stringResource(R.string.lang_arabic)) },
                    )
                    androidx.compose.material3.FilterChip(
                        selected = currentLanguage == AppLanguage.ENGLISH,
                        onClick = { LocaleManager.set(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.lang_english)) },
                    )
                }
            }
        }
    }

    if (showPrinterPicker) {
        if (printerCandidates.isEmpty() && !isScanningPrinters) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showPrinterPicker = false },
                confirmButton = {},
                title = { Text(stringResource(R.string.settings_choose_printer_title)) },
                text = { Text(stringResource(R.string.settings_no_printers_found)) },
            )
        } else {
            SearchPickerDialog(
                title = stringResource(R.string.settings_choose_printer_title),
                items = printerCandidates,
                label = { it.label },
                onSelect = {
                    printerScanJob?.cancel()
                    viewModel.selectPrinter(it)
                    showPrinterPicker = false
                },
                onDismiss = {
                    printerScanJob?.cancel()
                    showPrinterPicker = false
                },
                footer = if (isScanningPrinters) {
                    {
                        Text(
                            stringResource(R.string.settings_scanning_printers),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }

    if (showPushConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.settings_sync_push_confirm_title),
            message = stringResource(R.string.settings_sync_push_confirm_message),
            confirmLabel = stringResource(R.string.settings_sync_push),
            cancelLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showPushConfirm = false
                pushToFirebase()
            },
            onDismiss = { showPushConfirm = false },
        )
    }

    if (showPullConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.settings_sync_pull_confirm_title),
            message = stringResource(R.string.settings_sync_pull_confirm_message),
            confirmLabel = stringResource(R.string.settings_sync_pull),
            cancelLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showPullConfirm = false
                pullFromFirebase()
            },
            onDismiss = { showPullConfirm = false },
        )
    }

    if (showClearAllConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_all_confirm_title),
            message = stringResource(R.string.settings_clear_all_confirm_message),
            confirmLabel = stringResource(R.string.action_clear),
            cancelLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showClearAllConfirm = false
                viewModel.confirmClearAll()
            },
            onDismiss = { showClearAllConfirm = false },
        )
    }
}

@Composable
private fun SettingsSection(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LabelPillBackground, RoundedCornerShape(10.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue),
        )
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Icon(icon, contentDescription = null)
        }
    }
}

@Composable
private fun SettingsActionRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LabelPillBackground, RoundedCornerShape(10.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.TextButton(onClick = onClick) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Icon(icon, contentDescription = null)
            }
        }
    }
}
