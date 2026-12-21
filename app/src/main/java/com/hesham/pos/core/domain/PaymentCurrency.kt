package com.hesham.pos.core.domain

import java.math.RoundingMode

/**
 * Which currency a sales invoice or receipt is shown to the customer in — chosen on the screen
 * that opens every new invoice/receipt (client: "بعد كبست فاتورة جديدة او سند قبض بتطلع واجهة فيها
 * زرين ... سوري ... دولار").
 *
 * It is display only. Every stored amount stays in US dollars exactly as before ("الحسابات وكل
 * شي بيضل بالدولار بالنسبة الي"); a [SYP] document additionally has every amount shown and printed
 * in Syrian pounds at its own conversion rate, with no dollar figure anywhere the customer sees
 * ("بالنسبة للزبون ما بقى يشوف دولار بأي مكان ... حتى بالفاتورة").
 */
enum class PaymentCurrency { USD, SYP }

/** This dollar amount in whole Syrian pounds at [rate] — pounds are never shown with decimals. */
fun Money.toSyp(rate: Money): Money = Money((amount * rate.amount).setScale(0, RoundingMode.HALF_UP))
