package com.hesham.pos.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hesham.pos.R
import com.hesham.pos.core.designsystem.components.PrimaryButton
import com.hesham.pos.core.designsystem.components.PrimaryTile
import com.hesham.pos.core.designsystem.theme.HeshamTheme

enum class HomeDestination {
    NewInvoice, NewReceipt, SalesInvoices, PurchaseInvoices, Inventory, Customers, Reports, CashBox, Settings
}

/**
 * Home — Figma node 1:370 ("الشاشة الرئيسية").
 * Content is capped at 440dp and centered so it keeps the design's proportions on tablets.
 */
@Composable
fun HomeScreen(
    onNavigate: (HomeDestination) -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
    notificationCount: Int = 0,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // TopStart = top-right in RTL (as in the design), top-left in LTR.
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 24.dp),
            ) {
                BadgedBox(
                    badge = {
                        if (notificationCount > 0) {
                            Badge { Text("$notificationCount") }
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bell_ringing),
                        contentDescription = stringResource(R.string.cd_notifications),
                        tint = Color.Unspecified,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier.size(width = 198.dp, height = 188.dp),
                    contentScale = ContentScale.Fit,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    PrimaryTile(
                        text = stringResource(R.string.home_new_invoice),
                        onClick = { onNavigate(HomeDestination.NewInvoice) },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryTile(
                        text = stringResource(R.string.home_new_receipt),
                        onClick = { onNavigate(HomeDestination.NewReceipt) },
                        modifier = Modifier.weight(1f),
                    )
                }

                PrimaryButton(
                    text = stringResource(R.string.home_sales_invoices),
                    onClick = { onNavigate(HomeDestination.SalesInvoices) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_purchase_invoices),
                    onClick = { onNavigate(HomeDestination.PurchaseInvoices) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_inventory),
                    onClick = { onNavigate(HomeDestination.Inventory) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_customers),
                    onClick = { onNavigate(HomeDestination.Customers) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_reports),
                    onClick = { onNavigate(HomeDestination.Reports) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_cash_box),
                    onClick = { onNavigate(HomeDestination.CashBox) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = stringResource(R.string.home_settings),
                    onClick = { onNavigate(HomeDestination.Settings) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview(showBackground = true, locale = "ar", widthDp = 402, heightDp = 874)
@Composable
private fun HomeScreenPreview() {
    HeshamTheme { HomeScreen(onNavigate = {}, onNotificationsClick = {}) }
}
