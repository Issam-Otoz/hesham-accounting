package com.hesham.pos.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "hesham_settings")

enum class PrinterType { BLUETOOTH, USB }

data class SelectedPrinter(val type: PrinterType, val address: String, val label: String)

/**
 * Settings node (1:1561): printer on/off, print format (فاتورة/ايصال — see
 * [com.hesham.pos.feature.sales.InvoicePrinting] for what that toggle actually changes), and the
 * chosen printer device. PIN and backup/wipe are separate flows ([PinManager], [BackupManager]).
 */
@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {

    private val dataStore = context.dataStore

    val printerEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_PRINTER_ENABLED] ?: false }

    /** true = "فاتورة" (full invoice, with item lines); false = "ايصال" (receipt summary, no item lines). */
    val printAsInvoiceFormat: Flow<Boolean> = dataStore.data.map { it[KEY_PRINT_AS_INVOICE] ?: true }

    val selectedPrinter: Flow<SelectedPrinter?> = dataStore.data.map { prefs ->
        val type = prefs[KEY_PRINTER_TYPE]?.let { runCatching { PrinterType.valueOf(it) }.getOrNull() }
        val address = prefs[KEY_PRINTER_ADDRESS]
        val label = prefs[KEY_PRINTER_LABEL]
        if (type != null && address != null && label != null) SelectedPrinter(type, address, label) else null
    }

    suspend fun setPrinterEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_PRINTER_ENABLED] = enabled }
    }

    suspend fun setPrintAsInvoiceFormat(asInvoice: Boolean) {
        dataStore.edit { it[KEY_PRINT_AS_INVOICE] = asInvoice }
    }

    suspend fun setSelectedPrinter(printer: SelectedPrinter) {
        dataStore.edit {
            it[KEY_PRINTER_TYPE] = printer.type.name
            it[KEY_PRINTER_ADDRESS] = printer.address
            it[KEY_PRINTER_LABEL] = printer.label
        }
    }

    private companion object {
        val KEY_PRINTER_ENABLED = booleanPreferencesKey("printer_enabled")
        val KEY_PRINT_AS_INVOICE = booleanPreferencesKey("print_as_invoice")
        val KEY_PRINTER_TYPE = stringPreferencesKey("printer_type")
        val KEY_PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val KEY_PRINTER_LABEL = stringPreferencesKey("printer_label")
    }
}
