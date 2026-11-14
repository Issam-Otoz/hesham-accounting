package com.hesham.pos.navigation

import kotlinx.serialization.Serializable

sealed interface Route

@Serializable data object Home : Route
@Serializable data object NewInvoice : Route
@Serializable data object NewReceipt : Route
@Serializable data object SalesInvoices : Route
@Serializable data object PurchaseInvoices : Route
@Serializable data object Reports : Route
@Serializable data object Settings : Route

@Serializable data object Customers : Route
@Serializable data class CustomerCard(val id: Long) : Route
@Serializable data class CustomerEdit(val id: Long? = null) : Route

@Serializable data object Inventory : Route
@Serializable data class ItemCard(val id: Long) : Route
@Serializable data class ItemEdit(val id: Long? = null) : Route
@Serializable data object CategoryEdit : Route
