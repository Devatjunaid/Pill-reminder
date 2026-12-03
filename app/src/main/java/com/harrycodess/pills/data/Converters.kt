package com.harrycodess.pills.data

import androidx.room.TypeConverter
import java.time.LocalTime

class Converters {
    @TypeConverter
    fun timesToString(times: List<LocalTime>): String =
        times.joinToString(",") { "%02d:%02d".format(it.hour, it.minute) }

    @TypeConverter
    fun stringToTimes(value: String): List<LocalTime> =
        value.split(",").filter { it.isNotBlank() }.map { LocalTime.parse(it) }
}
