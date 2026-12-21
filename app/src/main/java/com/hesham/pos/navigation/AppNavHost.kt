package com.hesham.pos.navigation

import com.hesham.pos.R
import androidx.compose.ui.res.stringResource
import com.hesham.pos.feature.sales.CurrencyChoiceScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hesham.pos.feature.cashbox.CashBoxListRoute
import com.hesham.pos.feature.cashbox.DepositDetailRoute
import com.hesham.pos.feature.cashbox.DepositEditRoute
import com.hesham.pos.feature.cashbox.DepositSuccessScreen
import com.hesham.pos.feature.cashbox.NewDepositScreen
import com.hesham.pos.feature.cashbox.NewDepositViewModel
import com.hesham.pos.feature.customers.CustomerCardRoute
import com.hesham.pos.feature.customers.CustomerEditRoute
import com.hesham.pos.feature.customers.CustomerListRoute
import com.hesham.pos.feature.customers.CustomerStatementRoute
import com.hesham.pos.core.designsystem.components.PinGateDialog
import com.hesham.pos.core.security.PinGateViewModel
import com.hesham.pos.feature.home.HomeDestination
import com.hesham.pos.feature.home.HomeScreen
import com.hesham.pos.feature.inventory.CategoryEditRoute
import com.hesham.pos.feature.inventory.ItemCardRoute
import com.hesham.pos.feature.notifications.NotificationsRoute
import com.hesham.pos.feature.inventory.ItemEditRoute
import com.hesham.pos.feature.inventory.ItemListRoute
import com.hesham.pos.feature.inventory.ItemMovementRoute
import com.hesham.pos.feature.purchases.NewPurchaseScreen
import com.hesham.pos.feature.purchases.NewPurchaseViewModel
import com.hesham.pos.feature.purchases.PurchaseDetailRoute
import com.hesham.pos.feature.purchases.PurchaseEditRoute
import com.hesham.pos.feature.purchases.PurchaseListRoute
import com.hesham.pos.feature.receipts.NewReceiptScreen
import com.hesham.pos.feature.receipts.NewReceiptViewModel
import com.hesham.pos.feature.receipts.ReceiptDetailRoute
import com.hesham.pos.feature.receipts.ReceiptEditRoute
import com.hesham.pos.feature.receipts.ReceiptListRoute
import com.hesham.pos.feature.receipts.ReceiptSuccessRoute
import com.hesham.pos.feature.reports.NewReportScreen
import com.hesham.pos.feature.reports.NewReportViewModel
import com.hesham.pos.feature.reports.OverviewRoute
import com.hesham.pos.feature.reports.ReportDetailRoute
import com.hesham.pos.feature.reports.ReportListRoute
import com.hesham.pos.feature.reports.ReportsHubScreen
import com.hesham.pos.feature.sales.CartScreen
import com.hesham.pos.feature.sales.InvoiceDetailRoute
import com.hesham.pos.feature.sales.InvoiceSuccessRoute
import com.hesham.pos.feature.sales.ItemsScreen
import com.hesham.pos.feature.sales.NewInvoiceViewModel
import com.hesham.pos.feature.sales.PaymentScreen
import com.hesham.pos.feature.sales.PickCustomerScreen
import com.hesham.pos.feature.sales.SalesInvoiceListRoute
import com.hesham.pos.feature.settings.SettingsRoute

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Home) {
        composable<Home> {
            val pinGateViewModel: PinGateViewModel = hiltViewModel()
            val notificationsViewModel: com.hesham.pos.feature.notifications.NotificationsViewModel = hiltViewModel()
            val notificationsState by notificationsViewModel.uiState.collectAsStateWithLifecycle()
            var pendingDestination by remember { mutableStateOf<HomeDestination?>(null) }

            HomeScreen(
                onNavigate = { destination ->
                    if (destination in PIN_PROTECTED_DESTINATIONS && pinGateViewModel.isPinSet()) {
                        pendingDestination = destination
                    } else {
                        navController.navigate(destination.toRoute())
                    }
                },
                onNotificationsClick = { navController.navigate(Notifications) },
                notificationCount = notificationsState.lowStockItems.size,
            )

            pendingDestination?.let { destination ->
                PinGateDialog(
                    onVerify = pinGateViewModel::verifyPin,
                    onSuccess = {
                        navController.navigate(destination.toRoute())
                        pendingDestination = null
                    },
                    onDismiss = { pendingDestination = null },
                )
            }
        }
        composable<Notifications> {
            NotificationsRoute(
                onBack = back,
                onItemClick = { navController.navigate(ItemCard(it)) },
            )
        }
        composable<NewReceipt> {
            val viewModel: NewReceiptViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            NewReceiptScreen(
                uiState = uiState,
                onBack = back,
                onHistoryClick = { navController.navigate(Receipts) },
                onQueryChange = viewModel::onCustomerSearchChange,
                onSelectCustomer = viewModel::selectCustomer,
                onAmountChange = viewModel::onAmountChange,
                onConversionRateChange = viewModel::onConversionRateChange,
                onSypAmountChange = viewModel::onSypAmountChange,
                onDone = { viewModel.confirmReceipt() },
                onChooseCurrency = viewModel::chooseCurrency,
            )
            val receiptNumber = uiState.createdReceiptNumber
            if (receiptNumber != null) {
                LaunchedEffect(receiptNumber) {
                    navController.navigate(ReceiptSuccess(receiptNumber)) {
                        popUpTo<NewReceipt> { inclusive = true }
                    }
                }
            }
        }
        composable<ReceiptSuccess> { entry ->
            val route: ReceiptSuccess = entry.toRoute()
            ReceiptSuccessRoute(
                receiptNumber = route.receiptNumber,
                onDone = { navController.popBackStack(Home, inclusive = false) },
            )
        }
        composable<Receipts> {
            ReceiptListRoute(
                onBack = back,
                onReceiptClick = { id -> navController.navigate(ReceiptDetail(id)) },
            )
        }
        composable<ReceiptDetail> {
            ReceiptDetailRoute(
                onBack = back,
                onEdit = { id -> navController.navigate(ReceiptEdit(id)) },
            )
        }
        composable<ReceiptEdit> { ReceiptEditRoute(onBack = back) }

        composable<PurchaseInvoices> {
            PurchaseListRoute(
                onBack = back,
                onNewPurchase = { navController.navigate(NewPurchase) },
                onRowClick = { navController.navigate(PurchaseDetail(it)) },
            )
        }
        composable<PurchaseDetail> {
            PurchaseDetailRoute(
                onBack = back,
                onEdit = { navController.navigate(PurchaseEdit(it)) },
            )
        }
        composable<PurchaseEdit> { PurchaseEditRoute(onBack = back) }
        composable<NewPurchase> {
            val viewModel: NewPurchaseViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            NewPurchaseScreen(
                uiState = uiState,
                onBack = back,
                onCodeChange = viewModel::onCodeChange,
                onSuggestionSelected = viewModel::onSuggestionSelected,
                onPriceChange = viewModel::onPriceChange,
                onQtyChange = viewModel::onQtyChange,
                onDateChange = viewModel::onDateChange,
                onDone = { viewModel.confirmPurchase() },
            )
            LaunchedEffect(uiState.createdPurchaseNumber) {
                if (uiState.createdPurchaseNumber != null) back()
            }
        }
        composable<Reports> {
            ReportsHubScreen(
                onBack = back,
                onOverview = { navController.navigate(ReportOverview) },
                onReportType = { type -> navController.navigate(ReportList(type)) },
            )
        }
        composable<ReportOverview> { OverviewRoute(onBack = back) }
        composable<ReportList> {
            ReportListRoute(
                onBack = back,
                onReportClick = { id -> navController.navigate(ReportDetail(id)) },
                onNewReport = { type -> navController.navigate(NewReport(type)) },
            )
        }
        composable<NewReport> {
            val viewModel: NewReportViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            NewReportScreen(
                uiState = uiState,
                onBack = back,
                onSelectCustomer = viewModel::selectCustomer,
                onSelectItem = viewModel::selectItem,
                onSelectCategory = viewModel::selectCategory,
                onStartDateChange = viewModel::onStartDateChange,
                onEndDateChange = viewModel::onEndDateChange,
                onDone = { viewModel.confirmReport() },
            )
            val createdId = uiState.createdReportId
            if (createdId != null) {
                LaunchedEffect(createdId) {
                    navController.navigate(ReportDetail(createdId)) {
                        popUpTo<ReportList> { inclusive = false }
                    }
                }
            }
        }
        composable<ReportDetail> { ReportDetailRoute(onBack = back) }
        composable<Settings> { SettingsRoute(onBack = back) }

        composable<CashBox> {
            CashBoxListRoute(
                onBack = back,
                onAddMovement = { navController.navigate(NewDeposit) },
                onInvoiceClick = { id -> navController.navigate(InvoiceDetail(id)) },
                onDepositClick = { id -> navController.navigate(DepositDetail(id)) },
                onReceiptClick = { id -> navController.navigate(ReceiptDetail(id)) },
            )
        }
        composable<DepositDetail> {
            DepositDetailRoute(
                onBack = back,
                onEdit = { id -> navController.navigate(DepositEdit(id)) },
            )
        }
        composable<DepositEdit> { DepositEditRoute(onBack = back) }
        composable<NewDeposit> {
            val viewModel: NewDepositViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            NewDepositScreen(
                uiState = uiState,
                onBack = back,
                onReferenceNumberChange = viewModel::onReferenceNumberChange,
                onAmountChange = viewModel::onAmountChange,
                onDirectionChange = viewModel::onDirectionChange,
                onDateChange = viewModel::onDateChange,
                onDone = { viewModel.confirmDeposit() },
            )
            val depositNumber = uiState.createdDepositNumber
            if (depositNumber != null) {
                LaunchedEffect(depositNumber) {
                    navController.navigate(DepositSuccess(depositNumber)) {
                        popUpTo<NewDeposit> { inclusive = true }
                    }
                }
            }
        }
        composable<DepositSuccess> { entry ->
            val route: DepositSuccess = entry.toRoute()
            DepositSuccessScreen(
                depositNumber = route.depositNumber,
                onDone = { navController.popBackStack(Home, inclusive = false) },
            )
        }

        composable<Customers> {
            CustomerListRoute(
                onBack = back,
                onNewCustomer = { navController.navigate(CustomerEdit()) },
                onCustomerClick = { id -> navController.navigate(CustomerCard(id)) },
            )
        }
        composable<CustomerCard> {
            CustomerCardRoute(
                onBack = back,
                onEdit = { id -> navController.navigate(CustomerEdit(id)) },
                onMovement = { id -> navController.navigate(CustomerStatement(id)) },
            )
        }
        composable<CustomerEdit> { CustomerEditRoute(onBack = back) }
        composable<CustomerStatement> {
            CustomerStatementRoute(
                onBack = back,
                onInvoiceClick = { id -> navController.navigate(InvoiceDetail(id)) },
                onReceiptClick = { id -> navController.navigate(ReceiptDetail(id)) },
            )
        }

        composable<Inventory> {
            ItemListRoute(
                onBack = back,
                onNewItem = { navController.navigate(ItemEdit()) },
                onItemClick = { id -> navController.navigate(ItemCard(id)) },
            )
        }
        composable<ItemCard> {
            ItemCardRoute(
                onBack = back,
                onEdit = { id -> navController.navigate(ItemEdit(id)) },
                onMovement = { id -> navController.navigate(ItemMovement(id)) },
            )
        }
        composable<ItemEdit> {
            ItemEditRoute(
                onBack = back,
                onNewCategory = { navController.navigate(CategoryEdit()) },
                onEditCategory = { id -> navController.navigate(CategoryEdit(id)) },
            )
        }
        composable<CategoryEdit> { CategoryEditRoute(onBack = back) }
        composable<ItemMovement> {
            ItemMovementRoute(
                onBack = back,
                onInvoiceClick = { id -> navController.navigate(InvoiceDetail(id)) },
                onPurchaseLineClick = { id -> navController.navigate(PurchaseDetail(id)) },
            )
        }

        composable<SalesInvoices> {
            SalesInvoiceListRoute(
                onBack = back,
                onInvoiceClick = { id -> navController.navigate(InvoiceDetail(id)) },
            )
        }
        composable<InvoiceDetail> {
            InvoiceDetailRoute(
                onBack = back,
                onEdit = { id -> navController.navigate(InvoiceEditGraph(id)) },
            )
        }

        navigation<InvoiceEditGraph>(startDestination = InvoiceEditCart) {
            composable<InvoiceEditCart> { entry ->
                val viewModel = entry.sharedInvoiceEditViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                CartScreen(
                    uiState = uiState,
                    // Client: "ممكن بسهم العودة ارجع لاختيار اضافة القطع او اختيار السعر منه" —
                    // Cart is this graph's start destination (تعديل shows the already-added items
                    // first), so its back arrow must forward-navigate to Items rather than pop out
                    // of the graph entirely.
                    onBack = { navController.navigate(InvoiceEditItems) },
                    onIncrementQty = viewModel::incrementQty,
                    onDecrementQty = viewModel::decrementQty,
                    onQtyChange = viewModel::onQtyInputChange,
                    onRemove = viewModel::removeFromCart,
                    onPay = { navController.navigate(InvoiceEditPayment) },
                )
            }
            composable<InvoiceEditItems> { entry ->
                val viewModel = entry.sharedInvoiceEditViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ItemsScreen(
                    uiState = uiState,
                    onBack = back,
                    onSelectCategory = viewModel::selectCategory,
                    onIncrementQty = viewModel::incrementQty,
                    onDecrementQty = viewModel::decrementQty,
                    onQtyChange = viewModel::onQtyInputChange,
                    onPriceChange = viewModel::onPriceInputChange,
                    // Cart is already on the backstack below (Cart -> Items), so return to it by
                    // popping rather than pushing a second Cart entry.
                    onFinish = back,
                )
            }
            composable<InvoiceEditPayment> { entry ->
                val viewModel = entry.sharedInvoiceEditViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                PaymentScreen(
                    uiState = uiState,
                    onBack = back,
                    onCashUsdButton = viewModel::onCashUsdButtonClick,
                    onCashUsdChange = viewModel::onCashUsdChange,
                    onConversionRateChange = viewModel::onConversionRateChange,
                    onCashSypButton = viewModel::onCashSypButtonClick,
                    onCashSypUsdChange = viewModel::onCashSypUsdChange,
                    onDebtButton = viewModel::onDebtButtonClick,
                    onDiscountChange = viewModel::onDiscountChange,
                    onDone = { viewModel.confirmInvoice() },
                )
                if (uiState.savedEdit) {
                    LaunchedEffect(Unit) {
                        navController.popBackStack<InvoiceEditGraph>(inclusive = true)
                    }
                }
            }
        }

        navigation<NewInvoiceGraph>(startDestination = NewInvoicePickCustomer) {
            composable<NewInvoicePickCustomer> { entry ->
                val viewModel = entry.sharedNewInvoiceViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                // Client: every new invoice opens on a dollars / pounds choice. Shown in place of
                // the customer picker until made, so it stays the first thing seen without adding
                // a back-stack step (back from the picker still leaves the invoice).
                if (uiState.currency == null) {
                    CurrencyChoiceScreen(
                        title = stringResource(R.string.home_new_invoice),
                        onBack = back,
                        onChoose = { choice, rate -> viewModel.chooseCurrency(choice, rate) },
                    )
                    return@composable
                }
                PickCustomerScreen(
                    uiState = uiState,
                    onBack = back,
                    onQueryChange = viewModel::onCustomerSearchChange,
                    onSelectCustomer = viewModel::selectCustomer,
                    onDone = { navController.navigate(NewInvoiceItems) },
                )
            }
            composable<NewInvoiceItems> { entry ->
                val viewModel = entry.sharedNewInvoiceViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ItemsScreen(
                    uiState = uiState,
                    onBack = back,
                    onSelectCategory = viewModel::selectCategory,
                    onIncrementQty = viewModel::incrementQty,
                    onDecrementQty = viewModel::decrementQty,
                    onQtyChange = viewModel::onQtyInputChange,
                    onPriceChange = viewModel::onPriceInputChange,
                    onFinish = { navController.navigate(NewInvoiceCart) },
                )
            }
            composable<NewInvoiceCart> { entry ->
                val viewModel = entry.sharedNewInvoiceViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                CartScreen(
                    uiState = uiState,
                    onBack = back,
                    onIncrementQty = viewModel::incrementQty,
                    onDecrementQty = viewModel::decrementQty,
                    onQtyChange = viewModel::onQtyInputChange,
                    onRemove = viewModel::removeFromCart,
                    onPay = { navController.navigate(NewInvoicePayment) },
                )
            }
            composable<NewInvoicePayment> { entry ->
                val viewModel = entry.sharedNewInvoiceViewModel(navController)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                PaymentScreen(
                    uiState = uiState,
                    onBack = back,
                    onCashUsdButton = viewModel::onCashUsdButtonClick,
                    onCashUsdChange = viewModel::onCashUsdChange,
                    onConversionRateChange = viewModel::onConversionRateChange,
                    onCashSypButton = viewModel::onCashSypButtonClick,
                    onCashSypUsdChange = viewModel::onCashSypUsdChange,
                    onDebtButton = viewModel::onDebtButtonClick,
                    onDiscountChange = viewModel::onDiscountChange,
                    onDone = {
                        viewModel.confirmInvoice()
                    },
                )
                val invoiceNumber = uiState.createdInvoiceNumber
                if (invoiceNumber != null) {
                    LaunchedEffect(invoiceNumber) {
                        navController.navigate(NewInvoiceSuccess(invoiceNumber)) {
                            popUpTo<NewInvoiceGraph> { inclusive = true }
                        }
                    }
                }
            }
            composable<NewInvoiceSuccess> { entry ->
                val route: NewInvoiceSuccess = entry.toRoute()
                InvoiceSuccessRoute(
                    invoiceNumber = route.invoiceNumber,
                    onDone = { navController.popBackStack(Home, inclusive = false) },
                )
            }
        }
    }
}

@Composable
private fun NavBackStackEntry.sharedNewInvoiceViewModel(navController: NavHostController): NewInvoiceViewModel {
    val parentEntry = remember(this) { navController.getBackStackEntry(NewInvoiceGraph) }
    return hiltViewModel(parentEntry)
}

@Composable
private fun NavBackStackEntry.sharedInvoiceEditViewModel(navController: NavHostController): NewInvoiceViewModel {
    val parentEntry = remember(this) { navController.getBackStackEntry<InvoiceEditGraph>() }
    return hiltViewModel(parentEntry)
}

/** Home module designer note: these destinations are PIN-protected once an admin PIN is set. Cash box joins
 * this set — it's at least as financially sensitive as Reports/Settings. */
private val PIN_PROTECTED_DESTINATIONS = setOf(
    HomeDestination.PurchaseInvoices,
    HomeDestination.Inventory,
    HomeDestination.Customers,
    HomeDestination.Reports,
    HomeDestination.CashBox,
    HomeDestination.Settings,
)

private fun HomeDestination.toRoute(): Route = when (this) {
    HomeDestination.NewInvoice -> NewInvoiceGraph
    HomeDestination.NewReceipt -> NewReceipt
    HomeDestination.SalesInvoices -> SalesInvoices
    HomeDestination.PurchaseInvoices -> PurchaseInvoices
    HomeDestination.Inventory -> Inventory
    HomeDestination.Customers -> Customers
    HomeDestination.Reports -> Reports
    HomeDestination.CashBox -> CashBox
    HomeDestination.Settings -> Settings
}
