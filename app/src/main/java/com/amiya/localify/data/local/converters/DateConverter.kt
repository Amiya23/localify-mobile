package com.amiya.localify.data.local.converters

import androidx.room.TypeConverter
import java.time.Instant

/**
 * Type converter for Instant <-> Long (epoch milliseconds).
 */
class DateConverter {

    @TypeConverter
    fun fromInstant(instant: Instant?): Long? {
        return instant?.toEpochMilli()
    }

    @TypeConverter
    fun toInstant(millis: Long?): Instant? {
        return millis?.let { Instant.ofEpochMilli(it) }
    }
}