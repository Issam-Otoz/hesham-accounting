package com.hesham.pos.core.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.hesham.pos.core.domain.Money
import java.time.Instant

/**
 * Code is auto-sequential, e.g. "0C0001". Balance is cached; documents are the source of truth.
 * [phoneCountryCode] is digits only, no "+" (e.g. "963"); [phone] is the local number without it —
 * split so WhatsApp deep-linking (needs one digits-only international number) doesn't have to
 * guess where a single free-text phone string's country code ends.
 */
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val phoneCountryCode: String? = null,
    val phone: String?,
    val address: String?,
    val priceLevel: Int,
    val balance: Money,
    val lastVisit: Instant?,
    val createdAt: Instant,
)

/** Digits-only international number for WhatsApp deep links, e.g. "963991234567". Null if no phone on file. */
fun CustomerEntity.fullPhoneNumber(): String? =
    phone?.takeIf { it.isNotBlank() }?.let { "${phoneCountryCode.orEmpty()}$it" }

/** Human-readable form for display, e.g. "+963 991234567". Null if no phone on file. */
fun CustomerEntity.displayPhone(): String? =
    phone?.takeIf { it.isNotBlank() }?.let { "+${phoneCountryCode.orEmpty()} $it".trim() }
