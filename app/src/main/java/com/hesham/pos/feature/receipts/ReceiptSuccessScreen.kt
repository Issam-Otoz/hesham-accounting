package com.hesham.pos.feature.receipts

import android.widget.Toast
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
import com.hesham.pos.core.printing.SaveToDownloads
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.dispatchPrint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReceiptSuccessRoute(
    receiptNumber: String,
    onDone: () -> Unit,
    viewModel: ReceiptSuccessViewModel = hiltViewModel(),
    printSettingsViewModel: PrintSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val printSettings by printSettingsViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ReceiptSuccessScreen(
        receiptNumber = receiptNumber,
        onPrint = {
            val receipt = uiState.receipt
            if (receipt != null) {
                scope.launch(Dispatchers.Default) {
                    val doc = buildReceiptPrintDocument(context, receipt, uiState.customerName)
                    val bitmap = ReceiptPrintRenderer.render(context, doc)
                    dispatchPrint(context, printSettings, receipt.number, bitmap)
                }
            }
        },
        onSave = {
            val receipt = uiState.receipt
            if (receipt != null) {
                scope.launch(Dispatchers.Default) {
                    val doc = buildReceiptPrintDocument(context, receipt, uiState.customerName)
                    val bitmap = ReceiptPrintRenderer.render(context, doc)
                    val uri = PdfExporter.export(context, bitmap, receipt.number)
                    SaveToDownloads.save(context, uri, receipt.number)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.print_saved_to_downloads), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        },
        onSend = {
            val receipt = uiState.receipt
            if (receipt != null) {
                scope.launch(Dispatchers.Default) {
                    val doc = buildReceiptPrintDocument(context, receipt, uiState.customerName)
                    val bitmap = ReceiptPrintRenderer.render(context, doc)
                    val uri = PdfExporter.export(context, bitmap, receipt.number)
                    ShareSender.shareToContact(context, uri, uiState.customerPhone)
                }
            }
        },
        onDone = onDone,
    )
}

/** Receipt success — Figma node 10:452. Has an extra "حفظ" (save) button vs. the invoice success screen. */
@Composable
fun ReceiptSuccessScreen(
    receiptNumber: String,
    onPrint: () -> Unit = {},
    onSave: () -> Unit = {},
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
                stringResource(R.string.receipt_success_number, receiptNumber),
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
                    text = stringResource(R.string.action_save),
                    onClick = onSave,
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
