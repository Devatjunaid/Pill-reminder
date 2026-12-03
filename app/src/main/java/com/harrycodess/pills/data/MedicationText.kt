package com.harrycodess.pills.data

import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.MealTiming
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

fun LocalTime.display(): String = format(timeFormatter)

/** "2 capsules" */
fun Medication.doseText(): String = "$dose ${form.unit(dose)}"

/** "1 softgel · 1000 IU · with meal" */
fun Medication.doseDetail(): String = listOfNotNull(
    doseText(),
    strength.takeIf { it.isNotBlank() },
    meal.takeIf { it != MealTiming.ANY }?.label?.lowercase(),
).joinToString(" · ")

/** "2× daily", "Mon, Wed, Fri", "as needed" */
fun Medication.scheduleText(): String {
    val perDay = times.distinct().size
    return when (frequency) {
        Frequency.AS_NEEDED -> "as needed"
        Frequency.DAILY -> if (perDay == 1) "daily" else "$perDay× daily"
        Frequency.SPECIFIC_DAYS -> {
            val days = DayOfWeek.values()
                .filter { daysMask and (1 shl (it.value - 1)) != 0 }
                .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            if (perDay == 1) days else "$days · $perDay×"
        }
    }
}

/** "12 of 60 tablets left" */
fun Medication.stockText(): String =
    if (packSize > 0) "$stock of $packSize ${form.unit(packSize)} left" else "$stock ${form.unit(stock)} left"

/** "Refill in 4 days", "38 days supply", "As needed" */
fun Medication.supplyText(): String {
    val days = daysLeft ?: return "As needed"
    return when {
        stock <= 0 -> "Out of stock"
        isLow -> if (days == 1) "Refill in 1 day" else "Refill in $days days"
        else -> if (days == 1) "1 day supply" else "$days days supply"
    }
}
