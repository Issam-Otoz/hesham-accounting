package com.hesham.pos.feature.sales

import com.hesham.pos.core.ui.formatSyp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.hesham.pos.core.designsystem.components.DataTable
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.TableColumn
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ReceiptPrintRenderer
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.TablePrintRenderer
import com.hesham.pos.core.printing.dispatchPrint
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatQty
import com.hesham.pos.core.ui.formatUsd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailRoute(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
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

            DataTable(
                columns = listOf(
                    // Figma reference: a leading row-number column ("الرقم": 01, 02, 03...),
                    // matching every other table in the app and the print layout's own numbering
                    // (PrintItemRow.index) — this string resource already existed but was unused.
                    TableColumn(stringResource(R.string.invoice_line_column_number), weight = 0.5f) {
                        Text("${uiState.lines.indexOf(it) + 1}")
                    },
                    // Client: "عمود اسم القطعة يسع 20 محرف بكل سطر" — item names are long
                    // ("بوين النترا - توسان - كيا سول تعليب وكالة"), the other columns are short
                    // numbers, so the item column needs a much bigger share of the row's width.
                    TableColumn(stringResource(R.string.invoice_line_column_item), weight = 2.2f) {
                        Text(uiState.items[it.itemId]?.name.orEmpty())
                    },
                    TableColumn(stringResource(R.string.invoice_line_column_price), weight = 1.2f) { Text(invoice.amount(it.unitPriceUsd)) },
                    TableColumn(stringResource(R.string.invoice_line_column_qty), weight = 0.8f) { Text(it.qty.formatQty()) },
                    TableColumn(stringResource(R.string.invoice_line_column_total), weight = 1.2f) { Text(invoice.amount(it.lineTotalUsd)) },
                ),
                rows = uiState.lines,
                scrollable = false,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // A pounds invoice shows pounds throughout, like its printout; the rate stays on
                // screen (it is the shop's own view) but there is no dollar-cash line.
                val sypMode = invoice.isSypMode
                val unit = stringResource(R.string.currency_syp_suffix)
                Text("${stringResource(if (sypMode) R.string.invoice_detail_total_syp else R.string.invoice_detail_total_usd)} : ${invoice.amountWithUnit(invoice.totalUsd, unit)}")
                if (invoice.discountUsd > Money.ZERO) {
                    Text("${stringResource(R.string.payment_discount)} : ${invoice.amountWithUnit(invoice.discountUsd, unit)}")
                    Text("${stringResource(R.string.payment_total_after_discount)} : ${invoice.amountWithUnit(invoice.totalUsd - invoice.discountUsd, unit)}")
                }
                Text("${stringResource(R.string.invoice_detail_conversion_rate)} : ${invoice.conversionRate.formatUsd()}")
                if (!sypMode) {
                    Text("${stringResource(R.string.invoice_detail_cash_usd)} : ${invoice.paidUsdCash.formatUsd()}")
                }
                Text("${stringResource(if (sypMode) R.string.invoice_detail_cash else R.string.invoice_detail_cash_syp)} : ${if (sypMode) "${invoice.paidSypCash.formatSyp()} $unit" else invoice.paidSypCash.formatUsd()}")
                Text("${stringResource(R.string.payment_debt)} : ${invoice.amountWithUnit(invoice.debtUsd, unit)}")
                Text(
                    text = "${stringResource(R.string.invoice_detail_balance_after)} : ${invoice.amountWithUnit(invoice.balanceAfter, unit)}",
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
                        // Client: send must use the table/A4 layout, not the receipt-width print template.
                        scope.launch(Dispatchers.Default) {
                            val doc = buildInvoiceTablePrintDocument(context, invoice, uiState.customer?.name.orEmpty(), uiState.lines, uiState.items)
                            val bitmap = TablePrintRenderer.render(context, doc)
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
                    text = stringResource(R.string.action_edit),
                    onClick = { onEdit(invoice.id) },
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
