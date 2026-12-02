package com.hesham.pos.navigation

import com.hesham.pos.core.database.entities.ReportType
import kotlinx.serialization.Serializable

sealed interface Route

@Serializable data object Home : Route
@Serializable data object Notifications : Route
@Serializable data object NewReceipt : Route
@Serializable data class ReceiptSuccess(val receiptNumber: String) : Route
@Serializable data object Receipts : Route
@Serializable data class ReceiptDetail(val receiptId: Long) : Route
@Serializable data class ReceiptEdit(val receiptId: Long) : Route
@Serializable data object PurchaseInvoices : Route
@Serializable data object NewPurchase : Route
@Serializable data class PurchaseDetail(val lineId: Long) : Route
@Serializable data class PurchaseEdit(val lineId: Long) : Route
@Serializable data object Reports : Route
@Serializable data object ReportOverview : Route
@Serializable data class ReportList(val type: ReportType) : Route
@Serializable data class NewReport(val type: ReportType) : Route
@Serializable data class ReportDetail(val reportId: Long) : Route
@Serializable data object Settings : Route

@Serializable data object CashBox : Route
@Serializable data object NewDeposit : Route
@Serializable data class DepositSuccess(val depositNumber: String) : Route
@Serializable data class DepositDetail(val depositId: Long) : Route
@Serializable data class DepositEdit(val depositId: Long) : Route

@Serializable data object Customers : Route
@Serializable data class CustomerCard(val id: Long) : Route
@Serializable data class CustomerEdit(val id: Long? = null) : Route
@Serializable data class CustomerStatement(val customerId: Long) : Route

@Serializable data object Inventory : Route
@Serializable data class ItemCard(val id: Long) : Route
@Serializable data class ItemEdit(val id: Long? = null) : Route
@Serializable data object CategoryEdit : Route
@Serializable data class ItemMovement(val itemId: Long) : Route

@Serializable data object SalesInvoices : Route
@Serializable data class InvoiceDetail(val invoiceId: Long) : Route
@Serializable data class InvoiceEdit(val invoiceId: Long) : Route

/** Nested graph for the multi-step new-invoice wizard; all sub-screens share [NewInvoiceGraph]'s ViewModel. */
@Serializable data object NewInvoiceGraph : Route
@Serializable data object NewInvoicePickCustomer : Route
@Serializable data object NewInvoiceItems : Route
@Serializable data object NewInvoiceCart : Route
@Serializable data object NewInvoicePayment : Route
@Serializable data class NewInvoiceSuccess(val invoiceNumber: String) : Route
