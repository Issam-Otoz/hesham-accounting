package com.hesham.pos.core.ui

import com.hesham.pos.core.domain.Money
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** USD amounts display with 3 decimals, e.g. "100.000" (design shows 0.000). */
fun Money.formatUsd(): String = amount.setScale(3, RoundingMode.HALF_UP).toPlainString()

fun Instant.formatDate(): String = dateFormatter.format(this.atZone(ZoneId.systemDefault()))
