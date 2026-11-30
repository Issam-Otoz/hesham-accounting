package com.hesham.pos.feature.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.ChartEmptyState
import com.hesham.pos.core.designsystem.components.LabeledField
import com.hesham.pos.core.designsystem.components.LineChart
import com.hesham.pos.core.designsystem.theme.BalanceCredit
import com.hesham.pos.core.designsystem.theme.BalanceDebt
import com.hesham.pos.core.designsystem.theme.LabelPillBackground
import com.hesham.pos.core.ui.formatUsd
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

private val chartDateFormatter = DateTimeFormatter.ofPattern("d MMM")

/** Overview — see [OverviewRepository]'s doc comment for the full design rationale. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewRoute(
    onBack: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reports_overview)) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledField(label = stringResource(R.string.report_start_date), modifier = Modifier.weight(1f)) {
                    OptionalDatePickerField(date = uiState.startDate, onDateChange = viewModel::onStartDateChange, modifier = Modifier.fillMaxWidth())
                }
                LabeledField(label = stringResource(R.string.report_end_date), modifier = Modifier.weight(1f)) {
                    OptionalDatePickerField(date = uiState.endDate, onDateChange = viewModel::onEndDateChange, modifier = Modifier.fillMaxWidth())
                }
            }

            val data = uiState.data
            if (uiState.isLoading || data == null) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        label = stringResource(R.string.overview_total_sales),
                        icon = Icons.Filled.ShoppingCart,
                        metric = data.sales,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = stringResource(R.string.overview_net_profit),
                        icon = Icons.Filled.AttachMoney,
                        metric = data.profit,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        label = stringResource(R.string.overview_total_capital),
                        icon = Icons.Filled.AccountBalance,
                        metric = data.capital,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = stringResource(R.string.overview_total_debts),
                        icon = Icons.Filled.MoneyOff,
                        metric = data.debts,
                        modifier = Modifier.weight(1f),
                    )
                }

                ChartSection(title = stringResource(R.string.overview_total_sales), metric = data.sales, lineColor = MaterialTheme.colorScheme.primary)
                ChartSection(title = stringResource(R.string.overview_net_profit), metric = data.profit, lineColor = BalanceCredit)
                ChartSection(title = stringResource(R.string.overview_total_capital), metric = data.capital, lineColor = MaterialTheme.colorScheme.primary)
                ChartSection(title = stringResource(R.string.overview_total_debts), metric = data.debts, lineColor = BalanceDebt)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, icon: ImageVector, metric: OverviewMetric, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(LabelPillBackground, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(metric.total.formatUsd(), style = MaterialTheme.typography.titleMedium)
        ChangeBadge(metric.changePercent)
    }
}

@Composable
private fun ChangeBadge(changePercent: Double?) {
    if (changePercent == null) {
        Text("—", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        return
    }
    val isUp = changePercent >= 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
            contentDescription = null,
            tint = if (isUp) BalanceCredit else BalanceDebt,
            modifier = Modifier.padding(end = 4.dp),
        )
        Text(
            text = "${changePercent.absoluteValue.roundTo1Decimal()}%",
            style = MaterialTheme.typography.labelSmall,
            color = if (isUp) BalanceCredit else BalanceDebt,
        )
        Text(
            text = " ${stringResource(R.string.overview_vs_previous_period)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
        )
    }
}

@Composable
private fun ChartSection(title: String, metric: OverviewMetric, lineColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LabelPillBackground, RoundedCornerShape(10.dp))
            .padding(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (metric.series.isEmpty()) {
            ChartEmptyState(message = stringResource(R.string.overview_no_data))
        } else {
            LineChart(
                values = metric.series.map { it.value.amount.toFloat() },
                xLabels = metric.series.map { it.date.format(chartDateFormatter) },
                lineColor = lineColor,
                yAxisLabelFormatter = { formatCompact(it) },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private fun Double.roundTo1Decimal(): String = BigDecimal(this).setScale(1, RoundingMode.HALF_UP).toPlainString()

private fun formatCompact(value: Float): String {
    val abs = value.absoluteValue
    val sign = if (value < 0) "-" else ""
    return when {
        abs >= 1_000_000f -> "$sign${(abs / 1_000_000f).roundTo1DecimalFloat()}M"
        abs >= 1_000f -> "$sign${(abs / 1_000f).roundTo1DecimalFloat()}K"
        else -> "$sign${abs.toInt()}"
    }
}

private fun Float.roundTo1DecimalFloat(): String = BigDecimal(this.toDouble()).setScale(1, RoundingMode.HALF_UP).toPlainString()
