package com.hesham.pos.core.printing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hesham.pos.core.printing.escpos.EscPosPrintDispatcher
import com.hesham.pos.core.settings.SelectedPrinter
import com.hesham.pos.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PrintSettingsUiState(
    val printerEnabled: Boolean = false,
    val selectedPrinter: SelectedPrinter? = null,
    val printAsInvoiceFormat: Boolean = true,
) {
    /** Whether a print/send action should route through the raw ESC/POS engine instead of system print. */
    val useRawPrinter: Boolean get() = printerEnabled && selectedPrinter != null

    /** Width a table document must be re-flowed to when it is headed for the receipt printer; null = natural width. */
    val receiptFitWidth: Int? get() = if (useRawPrinter) EscPosPrintDispatcher.RECEIPT_WIDTH_DOTS else null
}

/**
 * Tiny, read-only, shared by every print/send button (Invoice/Receipt/Report Detail + Success) so
 * each screen's own ViewModel doesn't need its own copy of this settings-reading logic.
 */
@HiltViewModel
class PrintSettingsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<PrintSettingsUiState> = combine(
        settingsRepository.printerEnabled,
        settingsRepository.selectedPrinter,
        settingsRepository.printAsInvoiceFormat,
    ) { enabled, printer, asInvoice -> PrintSettingsUiState(enabled, printer, asInvoice) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrintSettingsUiState())
}
