package com.hesham.pos.feature.receipts

import com.hesham.pos.feature.sales.CurrencyChoiceScreen
import com.hesham.pos.core.domain.PaymentCurrency
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.CustomerEntity
import com.hesham.pos.core.database.entities.displayPhone
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.SearchField
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.ui.formatUsd

/**
 * New receipt — Figma node 1:11. Designer note: search for the customer, confirm via the card,
 * enter the amount in "نقد دولار"; "نقد سوري" stays locked until a conversion rate is entered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewReceiptScreen(
    uiState: NewReceiptUiState,
    onBack: () -> Unit,
    onHistoryClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCustomer: (CustomerEntity) -> Unit,
    onAmountChange: (String) -> Unit,
    onConversionRateChange: (String) -> Unit,
    onSypAmountChange: (String) -> Unit,
    onDone: () -> Unit,
    onChooseCurrency: (PaymentCurrency, String) -> Unit,
) {
    // Client: every new receipt opens on the same dollars / pounds choice as a new invoice.
    if (uiState.currency == null) {
        CurrencyChoiceScreen(
            title = stringResource(R.string.home_new_receipt),
            prompt = stringResource(R.string.currency_choice_prompt_receipt),
            onBack = onBack,
            onChoose = onChooseCurrency,
        )
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_new_receipt)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = onHistoryClick) {
                        Icon(Icons.AutoMirrored.Filled.List, stringResource(R.string.home_receipts))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SearchField(
                query = uiState.customerSearchQuery,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.pick_customer_search_hint),
                modifier = Modifier.fillMaxWidth(),
            )

            uiState.selectedCustomer?.let { customer ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text(customer.code, style = MaterialTheme.typography.bodySmall)
                    customer.displayPhone()?.let { Text("${stringResource(R.string.customer_field_phone)} : $it") }
                    customer.address?.let { Text("${stringResource(R.string.customer_field_address)} : $it") }
                    Text(
                        text = "${stringResource(R.string.pick_customer_balance)} : ${uiState.formatBalance(customer.balance)}",
                        color = if (customer.balance > Money.ZERO) BalanceDebt else BalanceCredit,
                    )

                    // Pounds receipt: no dollar-cash field (same as a pounds invoice).
                    if (!uiState.isSypMode) {
                        LabeledField(label = stringResource(R.string.payment_cash_usd), modifier = Modifier.padding(top = 16.dp)) {
                            AppTextField(
                                value = uiState.amountInput,
                                onValueChange = onAmountChange,
                                numeric = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    LabeledField(
                        label = stringResource(R.string.payment_conversion_rate),
                        modifier = if (uiState.isSypMode) Modifier.padding(top = 16.dp) else Modifier,
                    ) {
                        AppTextField(
                            value = uiState.conversionRateInput,
                            onValueChange = onConversionRateChange,
                            numeric = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LabeledField(label = stringResource(R.string.payment_cash_syp)) {
                        // Dollar mode: typed as the dollar value paid in pounds (client), with
                        // the pounds to collect shown underneath. Pounds mode: typed in pounds.
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AppTextField(
                                value = uiState.sypAmountInput,
                                onValueChange = onSypAmountChange,
                                enabled = uiState.isSypEnabled,
                                numeric = true,
                                placeholder = stringResource(
                                    if (uiState.isSypMode) R.string.payment_cash_syp_hint_syp else R.string.payment_cash_syp_hint,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            uiState.sypEquivalent?.let {
                                Text(
                                    stringResource(R.string.payment_syp_equivalent, it.formatUsd()),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                PrimaryButton(
                    text = stringResource(R.string.action_done),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            } ?: LazyColumn(modifier = Modifier.weight(1f)) {
                items(uiState.customerResults) { customer ->
                    ListItem(
                        headlineContent = { Text(customer.name) },
                        supportingContent = { Text(customer.code) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCustomer(customer) },
                    )
                }
            }
        }
    }
}
