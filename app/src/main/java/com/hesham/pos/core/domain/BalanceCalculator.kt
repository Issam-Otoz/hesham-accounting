package com.hesham.pos.core.domain

/**
 * Customer balance is a running total, not a stored fact: each sales invoice's debt
 * increases it, each receipt decreases it. Entities cache the result as balanceAfter.
 */
object BalanceCalculator {
    fun afterInvoice(previousBalance: Money, invoiceDebt: Money): Money = previousBalance + invoiceDebt
    fun afterReceipt(previousBalance: Money, receiptAmount: Money): Money = previousBalance - receiptAmount
}
