package com.hesham.pos.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.AppTextField
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.domain.Money
import com.hesham.pos.core.domain.PaymentCurrency
import com.hesham.pos.core.domain.PaymentSplitter
import java.math.BigDecimal

/**
 * Opens every new sales invoice and receipt (client: "بعد كبست فاتورة جديدة او سند قبض بتطلع واجهة
 * فيها زرين ومستطيل كتابة اسمه تحويل العملة بيكون تحت زر الدولار وفوق زر سوري"): a dollar button,
 * the conversion-rate field under it, and a pounds button under that. Dollars continue as before;
 * pounds only works once a rate is typed ("ما فيني اكبس سوري لحتى علي تحويل العملة").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyChoiceScreen(
    title: String,
    prompt: String = stringResource(R.string.currency_choice_prompt),
    onBack: () -> Unit,
    onChoose: (PaymentCurrency, rateInput: String) -> Unit,
) {
    var rateInput by rememberSaveable { mutableStateOf("") }
    val rateValid = PaymentSplitter.isSypEditable(rateInput.toMoneyOrNull())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(prompt, style = MaterialTheme.typography.titleMedium)
                PrimaryButton(
                    text = stringResource(R.string.currency_usd),
                    onClick = { onChoose(PaymentCurrency.USD, "") },
                    modifier = Modifier.fillMaxWidth(),
                )
                LabeledField(label = stringResource(R.string.payment_conversion_rate)) {
                    AppTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it },
                        numeric = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.currency_syp),
                    onClick = { onChoose(PaymentCurrency.SYP, rateInput) },
                    enabled = rateValid,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!rateValid) {
                    Text(
                        stringResource(R.string.currency_syp_needs_rate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun String.toMoneyOrNull(): Money? =
    if (isBlank()) null else runCatching { Money(BigDecimal(this)) }.getOrNull()
