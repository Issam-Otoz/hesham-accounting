package com.hesham.pos.feature.sales

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.hesham.pos.core.designsystem.components.ConfirmDialog
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.designsystem.theme.LabelPillBackground
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ReceiptPrintRenderer
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.dispatchPrint
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailRoute(
    onBack: () -> Unit,
    viewModel: InvoiceDetailViewModel = hiltViewModel(),
    printSettingsViewModel: PrintSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val printSettings by printSettingsViewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    val invoice = uiState.invoice ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.invoice_detail_title)) },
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${stringResource(R.string.invoice_detail_number_label)} : ${invoice.number}")
            Text("${stringResource(R.string.invoice_detail_customer_label)} : ${uiState.customer?.name.orEmpty()}")
            Text("${stringResource(R.string.invoice_detail_date_label)} : ${invoice.date.formatDate()}")

            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LabelPillBackground)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.invoice_line_column_item), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.invoice_line_column_price), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.invoice_line_column_qty), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.invoice_line_column_total), style = MaterialTheme.typography.labelMedium)
                }
                HorizontalDivider()
                uiState.lines.forEach { line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(uiState.items[line.itemId]?.name.orEmpty())
                        Text(line.unitPriceUsd.formatUsd())
                        Text("${line.qty}")
                        Text(line.lineTotalUsd.formatUsd())
                    }
                    HorizontalDivider()
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${stringResource(R.string.invoice_detail_total_usd)} : ${invoice.totalUsd.formatUsd()}")
                Text("${stringResource(R.string.invoice_detail_conversion_rate)} : ${invoice.conversionRate.amount.toPlainString()}")
                Text("${stringResource(R.string.invoice_detail_cash_usd)} : ${invoice.paidUsdCash.formatUsd()}")
                Text("${stringResource(R.string.invoice_detail_cash_syp)} : ${invoice.paidSypCash.amount.toPlainString()}")
                Text("${stringResource(R.string.payment_debt)} : ${invoice.debtUsd.formatUsd()}")
                Text(
                    text = "${stringResource(R.string.invoice_detail_balance_after)} : ${invoice.balanceAfter.formatUsd()}",
                    color = when {
                        invoice.balanceAfter > Money.ZERO -> BalanceDebt
                        invoice.balanceAfter < Money.ZERO -> BalanceCredit
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.action_send),
                    onClick = {
                        // Designer note: "send always as invoice format via WhatsApp" — unlike
                        // طباعة, إرسال ignores the فاتورة/ايصال toggle and always includes items.
                        scope.launch(Dispatchers.Default) {
                            val doc = buildInvoicePrintDocument(context, invoice, uiState.customer?.name.orEmpty(), uiState.lines, uiState.items)
                            val bitmap = ReceiptPrintRenderer.render(context, doc)
                            val uri = PdfExporter.export(context, bitmap, invoice.number)
                            ShareSender.share(context, uri)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_print),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildInvoicePrintDocument(
                                context, invoice, uiState.customer?.name.orEmpty(), uiState.lines, uiState.items,
                                includeItems = printSettings.printAsInvoiceFormat,
                            )
                            val bitmap = ReceiptPrintRenderer.render(context, doc)
                            dispatchPrint(context, printSettings, invoice.number, bitmap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            cancelLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showDeleteConfirm = false
                viewModel.onDelete()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
