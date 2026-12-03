package com.harrycodess.pills.data

import androidx.room.TypeConverter
import java.time.LocalTime
import java.util.Locale

class Converters {
    // Always ASCII digits: with the phone's locale, Arabic, Persian, Bengali and other languages
    // would write native digits ("٠٨:٠٠") that LocalTime.parse can't read back.
    @TypeConverter
    fun timesToString(times: List<LocalTime>): String =
        times.joinToString(",") { String.format(Locale.ROOT, "%02d:%02d", it.hour, it.minute) }

    @TypeConverter
    fun stringToTimes(value: String): List<LocalTime> =
        value.split(",").mapNotNull { parseTime(it) }

    companion object {
        /** Reads "HH:mm", including values saved with native digits by version 1.0.2 and earlier. */
        fun parseTime(raw: String): LocalTime? {
            val ascii = buildString {
                raw.trim().forEach { c ->
                    val digit = Character.digit(c, 10)
                    append(if (digit >= 0) ('0' + digit) else c)
                }
            }
            if (ascii.isBlank()) return null
            return runCatching { LocalTime.parse(ascii) }.getOrNull()
        }
    }
}
