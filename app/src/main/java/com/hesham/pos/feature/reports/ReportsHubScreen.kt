package com.hesham.pos.feature.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.designsystem.components.PrimaryButton

/** Reports hub — Figma node 1:1122. Five buttons, confirmed via the file's text dump. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsHubScreen(
    onBack: () -> Unit,
    onOverview: () -> Unit,
    onReportType: (ReportType) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_reports)) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrimaryButton(text = stringResource(R.string.reports_overview), onClick = onOverview, modifier = Modifier.fillMaxWidth())
            PrimaryButton(text = stringResource(R.string.reports_sales), onClick = { onReportType(ReportType.SALES) }, modifier = Modifier.fillMaxWidth())
            PrimaryButton(text = stringResource(R.string.reports_profit), onClick = { onReportType(ReportType.PROFIT) }, modifier = Modifier.fillMaxWidth())
            PrimaryButton(text = stringResource(R.string.reports_inventory), onClick = { onReportType(ReportType.INVENTORY) }, modifier = Modifier.fillMaxWidth())
            PrimaryButton(text = stringResource(R.string.reports_debt), onClick = { onReportType(ReportType.DEBT) }, modifier = Modifier.fillMaxWidth())
        }
    }
}
