package com.harrycodess.pills.data

import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.MealTiming
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** Built per call so a language change shows up without restarting the app. */
fun LocalTime.display(): String = format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))

/** "2", "0.5", "12.25": at most two decimals, no trailing zeros. */
fun Double.qty(): String = DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.getDefault())).format(this)

/** "2.5" with ASCII digits whatever the language, for pre-filling editable quantity fields. */
fun Double.qtyPlain(): String = DecimalFormat("0.###", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(this)

/** Parses what the user typed in a quantity field, accepting "2.5" and "2,5". */
fun parseQty(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/**
 * Keeps digits (turned into ASCII, so Arabic or Persian keyboards work) and a single decimal
 * separator, for quantity text fields.
 */
fun cleanQtyInput(text: String, maxLength: Int = 7): String {
    val out = StringBuilder()
    var seenSeparator = false
    for (c in text) {
        val digit = Character.digit(c, 10)
        when {
            digit >= 0 -> out.append('0' + digit)
            (c == '.' || c == ',' || c == '\u066B') && !seenSeparator -> { out.append('.'); seenSeparator = true }
        }
    }
    return out.toString().take(maxLength)
}

/** "2 capsules", "0.5 tablets" */
fun Medication.doseText(): String = "${dose.qty()} ${form.unit(dose)}"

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

/** "7 tablets", "2.5 ml" */
fun Medication.stockAmountText(): String = "${stock.qty()} ${form.unit(stock)}"

/** "12 of 60 tablets left" */
fun Medication.stockText(): String =
    if (packSize > 0) "${stock.qty()} of ${packSize.qty()} ${form.unit(packSize)} left" else "${stockAmountText()} left"

/** "Refill in 4 days", "38 days supply", "As needed" */
fun Medication.supplyText(): String {
    val days = daysLeft ?: return "As needed"
    return when {
        stock <= 0 -> "Out of stock"
        isLow -> if (days == 1) "Refill in 1 day" else "Refill in $days days"
        else -> if (days == 1) "1 day supply" else "$days days supply"
    }
}
