package com.hesham.pos.core.database.converters

import androidx.room.TypeConverter
import com.hesham.pos.core.database.entities.ReportType
import com.hesham.pos.core.domain.Money
import java.math.BigDecimal
import java.time.Instant

class MoneyConverters {
    @TypeConverter
    fun fromMoney(money: Money?): String? = money?.amount?.toPlainString()

    @TypeConverter
    fun toMoney(value: String?): Money? = value?.let { Money(BigDecimal(it)) }
}

class InstantConverters {
    @TypeConverter
    fun fromInstant(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun toInstant(epochMilli: Long?): Instant? = epochMilli?.let { Instant.ofEpochMilli(it) }
}

class ReportTypeConverters {
    @TypeConverter
    fun fromReportType(type: ReportType?): String? = type?.name

    @TypeConverter
    fun toReportType(value: String?): ReportType? = value?.let { ReportType.valueOf(it) }
}
