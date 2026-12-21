package com.hesham.pos.feature.sales

import com.hesham.pos.core.ui.formatSyp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    uiState: NewInvoiceUiState,
    onBack: () -> Unit,
    onCashUsdButton: () -> Unit,
    onCashUsdChange: (String) -> Unit,
    onConversionRateChange: (String) -> Unit,
    onCashSypButton: () -> Unit,
    onCashSypUsdChange: (String) -> Unit,
    onDebtButton: () -> Unit,
    onDiscountChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.payment_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        // Scrollable + keyboard-aware: on a phone the keyboard covers the lower half of this
        // screen (totals, balance line, "تم"), and on a landscape tablet the column is simply
        // taller than the screen — either way everything below the fold was unreachable.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.payment_choose_method), style = MaterialTheme.typography.titleMedium)

            // Pounds mode (chosen when the invoice was opened): no dollar-cash row at all —
            // client: "بيمحي نقد دولار".
            if (!uiState.isSypMode) {
                PaymentRow(
                    buttonLabel = stringResource(R.string.payment_cash_usd),
                    onButtonClick = onCashUsdButton,
                ) {
                    AppTextField(
                        value = uiState.cashUsdInput,
                        onValueChange = onCashUsdChange,
                        numeric = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_conversion_rate),
                onButtonClick = {},
            ) {
                AppTextField(
                    value = uiState.conversionRateInput,
                    onValueChange = onConversionRateChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Client: "نقد سوري ... بتاخد دولار مو سوري، بكتب فيها كم دولار رح يعطيني ياهم سوري،
            // وتحت المستطيل بيكتب (يعادل سوري 7000000)" — typed in dollars, with the pounds to
            // collect shown underneath. The invoice itself still records/prints the pounds.
            PaymentRow(
                buttonLabel = stringResource(R.string.payment_cash_syp),
                onButtonClick = onCashSypButton,
                // Dollar mode only: the field is a dollar value and this shows the pounds for it.
                // In pounds mode the field already is pounds.
                caption = if (!uiState.isSypMode && uiState.cashSyp > Money.ZERO) {
                    stringResource(R.string.payment_syp_equivalent, uiState.cashSyp.formatUsd())
                } else {
                    null
                },
            ) {
                AppTextField(
                    value = uiState.cashSypUsdInput,
                    onValueChange = onCashSypUsdChange,
                    enabled = uiState.isSypEditable,
                    numeric = true,
                    placeholder = stringResource(
                        if (uiState.isSypMode) R.string.payment_cash_syp_hint_syp else R.string.payment_cash_syp_hint,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PaymentRow(
                buttonLabel = stringResource(R.string.payment_debt),
                onButtonClick = onDebtButton,
            ) {
                AppTextField(
                    value = if (uiState.isSypMode) uiState.debtSyp.formatSyp() else uiState.debtUsd.formatUsd(),
                    onValueChange = {},
                    readOnly = true,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Client: "اضافة زر خصم عند الدفع بفاتورة المبيعات... قادر على قراءة الفواصل مثل نصف
            // دولار" — a fixed-amount discount, decimals allowed, subtracted from the cart total
            // before it's split between cash/debt (see NewInvoiceUiState.payableTotal).
            LabeledField(label = stringResource(R.string.payment_discount)) {
                AppTextField(
                    value = uiState.discountInput,
                    onValueChange = onDiscountChange,
                    numeric = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val sypMode = uiState.isSypMode
            // Pounds invoice: every amount here carries "ليرة سورية" after it (client).
            val unit = if (sypMode) " " + stringResource(R.string.currency_syp_suffix) else ""
            Text(
                "${stringResource(if (sypMode) R.string.invoice_detail_total_syp else R.string.invoice_detail_total_usd)} : ${if (sypMode) uiState.cartTotalSyp.formatSyp() else uiState.cartTotal.formatUsd()}$unit",
                style = MaterialTheme.typography.titleMedium,
            )
            if (uiState.discount > Money.ZERO) {
                Text(
                    "${stringResource(R.string.payment_discount)} : ${if (sypMode) uiState.discountSyp.formatSyp() else uiState.discount.formatUsd()}$unit",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "${stringResource(R.string.payment_total_after_discount)} : ${if (sypMode) uiState.payableSyp.formatSyp() else uiState.payableTotal.formatUsd()}$unit",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            // Client: "الرصيد بعد الفاتورة بيتغير مع تغير نوع الدفع دين او كاش — المفروض يكون ثابت
            // يلي هو الفاتورة الحالية + الرصيد القديم". So on this screen the line is the previous
            // balance plus the whole invoice (after discount), and does NOT move as the cash/debt
            // split is edited. Green for credit / red for debt. The balance actually stored on the
            // invoice and the customer (previous + unpaid part only) is unchanged by this.
            val balanceAfter = uiState.displayBalanceAfter
            Text(
                "${stringResource(R.string.invoice_detail_balance_after)} : ${uiState.formatAmount(balanceAfter)}$unit",
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    balanceAfter > Money.ZERO -> BalanceDebt
                    balanceAfter < Money.ZERO -> BalanceCredit
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )

            PrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun PaymentRow(
    buttonLabel: String,
    onButtonClick: () -> Unit,
    caption: String? = null,
    field: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryButton(text = buttonLabel, onClick = onButtonClick, modifier = Modifier.width(PaymentButtonWidth))
            Box(Modifier.weight(1f)) { field() }
        }
        if (caption != null) {
            // Indented past the button so it sits directly under the field it explains.
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = PaymentButtonWidth + 8.dp),
            )
        }
    }
}

private val PaymentButtonWidth = 136.dp
