package com.hesham.pos.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hesham.pos.R
import com.hesham.pos.feature.customers.CustomerCardRoute
import com.hesham.pos.feature.customers.CustomerEditRoute
import com.hesham.pos.feature.customers.CustomerListRoute
import com.hesham.pos.feature.home.HomeDestination
import com.hesham.pos.feature.home.HomeScreen
import com.hesham.pos.feature.inventory.CategoryEditRoute
import com.hesham.pos.feature.inventory.ItemCardRoute
import com.hesham.pos.feature.inventory.ItemEditRoute
import com.hesham.pos.feature.inventory.ItemListRoute
import com.hesham.pos.feature.placeholder.PlaceholderScreen
import com.hesham.pos.feature.settings.SettingsScreen

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Home) {
        composable<Home> {
            HomeScreen(
                onNavigate = { destination -> navController.navigate(destination.toRoute()) },
                onNotificationsClick = { /* Phase 3: low-stock notifications */ },
            )
        }
        composable<NewInvoice> { PlaceholderScreen(stringResource(R.string.home_new_invoice), back) }
        composable<NewReceipt> { PlaceholderScreen(stringResource(R.string.home_new_receipt), back) }
        composable<SalesInvoices> { PlaceholderScreen(stringResource(R.string.home_sales_invoices), back) }
        composable<PurchaseInvoices> { PlaceholderScreen(stringResource(R.string.home_purchase_invoices), back) }
        composable<Reports> { PlaceholderScreen(stringResource(R.string.home_reports), back) }
        composable<Settings> { SettingsScreen(onBack = back) }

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
                onMovement = { /* Phase 3: customer statement */ },
            )
        }
        composable<CustomerEdit> { CustomerEditRoute(onBack = back) }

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
                onMovement = { /* Phase 3: item movement */ },
            )
        }
        composable<ItemEdit> {
            ItemEditRoute(
                onBack = back,
                onNewCategory = { navController.navigate(CategoryEdit) },
            )
        }
        composable<CategoryEdit> { CategoryEditRoute(onBack = back) }
    }
}

private fun HomeDestination.toRoute(): Route = when (this) {
    HomeDestination.NewInvoice -> NewInvoice
    HomeDestination.NewReceipt -> NewReceipt
    HomeDestination.SalesInvoices -> SalesInvoices
    HomeDestination.PurchaseInvoices -> PurchaseInvoices
    HomeDestination.Inventory -> Inventory
    HomeDestination.Customers -> Customers
    HomeDestination.Reports -> Reports
    HomeDestination.Settings -> Settings
}
