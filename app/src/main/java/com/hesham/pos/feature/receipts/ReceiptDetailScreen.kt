package com.hesham.pos.feature.receipts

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
import com.hesham.pos.core.printing.PdfExporter
import com.hesham.pos.core.printing.PrintSettingsViewModel
import com.hesham.pos.core.printing.ReceiptPrintRenderer
import com.hesham.pos.core.printing.ShareSender
import com.hesham.pos.core.printing.dispatchPrint
import com.hesham.pos.core.ui.formatDate
import com.hesham.pos.core.ui.formatUsd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Receipt detail — Figma node 1:636. Fields and تعديل/حذف/طباعة/إرسال buttons read directly from the file. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailRoute(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: ReceiptDetailViewModel = hiltViewModel(),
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

    val receipt = uiState.receipt ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.receipt_detail_title)) },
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
            Text("${stringResource(R.string.receipt_detail_number_label)} : ${receipt.number}")
            Text("${stringResource(R.string.receipt_detail_date_label)} : ${receipt.date.formatDate()}")
            Text("${stringResource(R.string.receipt_detail_customer_label)} : ${uiState.customer?.name.orEmpty()}")
            // Pounds receipt: pounds throughout, no dollar-cash line (rate kept on this screen).
            if (!receipt.isSypMode) {
                Text("${stringResource(R.string.receipt_detail_amount_usd)} : ${receipt.amountUsd.formatUsd()}")
            }
            Text("${stringResource(R.string.receipt_detail_conversion_rate)} : ${receipt.conversionRate.formatUsd()}")
            if (receipt.isSypMode) {
                // Same wording as its printout: "المبلغ : X ليرة سورية" (client).
                val unit = stringResource(R.string.currency_syp_suffix)
                Text("${stringResource(R.string.receipt_detail_amount)} : ${receipt.amountSyp.formatSyp()} $unit")
                Text("${stringResource(R.string.receipt_detail_balance_after)} : ${receipt.amount(receipt.balanceAfter)} $unit")
            } else {
                Text("${stringResource(R.string.receipt_detail_amount_syp)} : ${receipt.amountSyp.formatUsd()}")
                Text("${stringResource(R.string.receipt_detail_balance_after)} : ${receipt.amount(receipt.balanceAfter)}")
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
                        scope.launch(Dispatchers.Default) {
                            val doc = buildReceiptPrintDocument(context, receipt, uiState.customer?.name.orEmpty())
                            val bitmap = ReceiptPrintRenderer.render(context, doc)
                            val uri = PdfExporter.export(context, bitmap, receipt.number)
                            ShareSender.share(context, uri)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_print),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            val doc = buildReceiptPrintDocument(context, receipt, uiState.customer?.name.orEmpty())
                            val bitmap = ReceiptPrintRenderer.render(context, doc)
                            dispatchPrint(context, printSettings, receipt.number, bitmap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.action_edit),
                    onClick = { onEdit(receipt.id) },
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
