package com.hesham.pos.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ReceiptPrintRenderer
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.TablePrintRenderer
import com.hesham.pos.core.printing.dispatchPrint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun InvoiceSuccessRoute(
    invoiceNumber: String,
    onDone: () -> Unit,
    viewModel: InvoiceSuccessViewModel = hiltViewModel(),
    printSettingsViewModel: PrintSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val printSettings by printSettingsViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    InvoiceSuccessScreen(
        invoiceNumber = invoiceNumber,
        onPrint = {
            val invoice = uiState.invoice
            if (invoice != null) {
                scope.launch(Dispatchers.Default) {
                    val doc = buildInvoicePrintDocument(
                        context, invoice, uiState.customerName, uiState.lines, uiState.items,
                        includeItems = printSettings.printAsInvoiceFormat,
                    )
                    val bitmap = ReceiptPrintRenderer.render(context, doc)
                    dispatchPrint(context, printSettings, invoice.number, bitmap)
                }
            }
        },
        onSend = {
            val invoice = uiState.invoice
            if (invoice != null) {
                scope.launch(Dispatchers.Default) {
                    val doc = buildInvoiceTablePrintDocument(context, invoice, uiState.customerName, uiState.lines, uiState.items)
                    val bitmap = TablePrintRenderer.render(context, doc)
                    val uri = PdfExporter.export(context, bitmap, invoice.number)
                    ShareSender.shareToContact(context, uri, uiState.customerPhone)
                }
            }
        },
        onDone = onDone,
    )
}

@Composable
fun InvoiceSuccessScreen(
    invoiceNumber: String,
    onPrint: () -> Unit = {},
    onSend: () -> Unit = {},
    onDone: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = BalanceCredit,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Text(
                stringResource(R.string.invoice_success_title),
                style = MaterialTheme.typography.headlineSmall,
                color = BalanceCredit,
            )
            Text(
                stringResource(R.string.invoice_success_number, invoiceNumber),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 32.dp),
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.action_print),
                    onClick = onPrint,
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_send),
                    onClick = onSend,
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_done),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
