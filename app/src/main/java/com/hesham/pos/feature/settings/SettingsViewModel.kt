package com.hesham.pos.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.backup.BackupManager
import com.hesham.pos.core.database.AppDatabase
import com.hesham.pos.core.security.PinManager
import com.hesham.pos.core.settings.PrinterCandidate
import com.hesham.pos.core.settings.SelectedPrinter
import com.hesham.pos.core.settings.SettingsRepository
import com.hesham.pos.core.sync.FirebaseSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val printerEnabled: Boolean = false,
    val printAsInvoiceFormat: Boolean = true,
    val selectedPrinter: SelectedPrinter? = null,
    val isPinSet: Boolean = false,
    val oldPassword: String = "",
    val newPassword: String = "",
    val passwordJustSet: Boolean = false,
    val passwordCleared: Boolean = false,
    val passwordError: Boolean = false,
    val clearAllPassword: String = "",
    val clearAllError: Boolean = false,
    val cleared: Boolean = false,
)

private data class FormState(
    val oldPassword: String = "",
    val newPassword: String = "",
    val passwordJustSet: Boolean = false,
    val passwordCleared: Boolean = false,
    val passwordError: Boolean = false,
    val clearAllPassword: String = "",
    val clearAllError: Boolean = false,
    val cleared: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val pinManager: PinManager,
    private val database: AppDatabase,
) : ViewModel() {

    private val formState = MutableStateFlow(FormState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.printerEnabled,
        settingsRepository.printAsInvoiceFormat,
        settingsRepository.selectedPrinter,
        formState,
    ) { enabled, asInvoice, printer, form ->
        SettingsUiState(
            printerEnabled = enabled,
            printAsInvoiceFormat = asInvoice,
            selectedPrinter = printer,
            isPinSet = pinManager.isPinSet(),
            oldPassword = form.oldPassword,
            newPassword = form.newPassword,
            passwordJustSet = form.passwordJustSet,
            passwordCleared = form.passwordCleared,
            passwordError = form.passwordError,
            clearAllPassword = form.clearAllPassword,
            clearAllError = form.clearAllError,
            cleared = form.cleared,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setPrinterEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPrinterEnabled(enabled) }
    }

    fun setPrintFormat(asInvoice: Boolean) {
        viewModelScope.launch { settingsRepository.setPrintAsInvoiceFormat(asInvoice) }
    }

    fun selectPrinter(candidate: PrinterCandidate) {
        viewModelScope.launch {
            settingsRepository.setSelectedPrinter(SelectedPrinter(candidate.type, candidate.address, candidate.label))
            // Picking a printer is the user saying "print on this" — leaving the separate on/off
            // switch off would silently keep routing every print to the system print dialog.
            settingsRepository.setPrinterEnabled(true)
        }
    }

    fun onOldPasswordChange(value: String) = formState.update { it.copy(oldPassword = value, passwordError = false, passwordJustSet = false, passwordCleared = false) }
    fun onNewPasswordChange(value: String) = formState.update { it.copy(newPassword = value, passwordJustSet = false, passwordCleared = false) }

    /**
     * First-time setup (no PIN yet) skips the old-password check — nothing to verify against.
     * Leaving the new-password field blank (with a correct old password, when one is already set) removes the PIN entirely.
     */
    fun confirmPasswordChange() {
        val state = formState.value
        if (!pinManager.isPinSet() && state.newPassword.isBlank()) return
        if (pinManager.isPinSet() && !pinManager.verifyPin(state.oldPassword)) {
            formState.update { it.copy(passwordError = true) }
            return
        }
        if (state.newPassword.isBlank()) {
            pinManager.clearPin()
            formState.value = FormState(passwordCleared = true)
        } else {
            pinManager.setPin(state.newPassword)
            formState.value = FormState(passwordJustSet = true)
        }
    }

    fun onClearAllPasswordChange(value: String) = formState.update { it.copy(clearAllPassword = value, clearAllError = false) }

    /** Wipes business data (Room's own tables) and the admin PIN — "clear all data" is a full reset, not a partial one. */
    fun confirmClearAll() {
        val state = formState.value
        if (pinManager.isPinSet() && !pinManager.verifyPin(state.clearAllPassword)) {
            formState.update { it.copy(clearAllError = true) }
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { database.clearAllTables() }
            pinManager.clearPin()
            formState.update { it.copy(cleared = true) }
        }
    }

    suspend fun exportBackup(context: Context, destination: Uri): Result<Unit> =
        runCatching { withContext(Dispatchers.IO) { BackupManager.export(context, database, destination) } }

    /** Caller must call [com.hesham.pos.core.backup.BackupManager.restartApp] immediately after a successful result. */
    suspend fun importBackup(context: Context, source: Uri): Result<Unit> =
        runCatching { withContext(Dispatchers.IO) { BackupManager.import(context, database, source) } }

    suspend fun pushToFirebase(context: Context): Result<Unit> =
        runCatching { withContext(Dispatchers.IO) { FirebaseSyncManager.push(context, database) } }

    /** Caller must call [com.hesham.pos.core.backup.BackupManager.restartApp] immediately after a successful result. */
    suspend fun pullFromFirebase(context: Context): Result<Unit> =
        runCatching { withContext(Dispatchers.IO) { FirebaseSyncManager.pull(context, database) } }
}
