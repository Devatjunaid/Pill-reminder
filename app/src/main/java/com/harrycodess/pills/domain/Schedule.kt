package com.harrycodess.pills.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// Pure scheduling and stock maths. No Android imports, so it is unit tested on the JVM.

enum class Frequency { DAILY, SPECIFIC_DAYS, AS_NEEDED }

enum class MedKind(val label: String) { SUPPLEMENT("Supplement"), MEDICATION("Medication") }

enum class MedForm(val label: String, val unitSingular: String, val unitPlural: String) {
    TABLET("Tablet", "tablet", "tablets"),
    CAPSULE("Capsule", "capsule", "capsules"),
    SOFTGEL("Softgel", "softgel", "softgels"),
    LIQUID("Liquid", "ml", "ml"),
    POWDER("Powder", "scoop", "scoops"),
    DROPS("Drops", "drop", "drops");

    fun unit(count: Int) = if (count == 1) unitSingular else unitPlural
    fun unit(count: Double) = if (count == 1.0) unitSingular else unitPlural
}

enum class MealTiming(val label: String) {
    ANY("Any time"),
    BEFORE("Before meal"),
    WITH("With meal"),
    AFTER("After meal"),
}

enum class DayPart(val label: String) { MORNING("Morning"), AFTERNOON("Afternoon"), EVENING("Evening") }

/** Bit 0 is Monday, bit 6 is Sunday. */
const val ALL_DAYS = 0b1111111

fun DayOfWeek.bit(): Int = 1 shl (value - 1)

fun dayPartOf(time: LocalTime): DayPart = when {
    time.hour < 12 -> DayPart.MORNING
    time.hour < 17 -> DayPart.AFTERNOON
    else -> DayPart.EVENING
}

data class DoseRule(
    val frequency: Frequency,
    val daysMask: Int,
    val times: List<LocalTime>,
) {
    private val sortedTimes = times.distinct().sorted()

    fun isScheduledOn(date: LocalDate): Boolean = when (frequency) {
        Frequency.DAILY -> true
        Frequency.SPECIFIC_DAYS -> daysMask and date.dayOfWeek.bit() != 0
        Frequency.AS_NEEDED -> false
    }

    fun slotsOn(date: LocalDate): List<LocalTime> =
        if (isScheduledOn(date)) sortedTimes else emptyList()

    /** The first reminder strictly after [after], or null if this rule never reminds. */
    fun nextOccurrence(after: ZonedDateTime): ZonedDateTime? {
        if (frequency == Frequency.AS_NEEDED || sortedTimes.isEmpty()) return null
        if (frequency == Frequency.SPECIFIC_DAYS && daysMask and ALL_DAYS == 0) return null
        val start = after.toLocalDate()
        // Eight days covers a weekly rule whose only day is today, earlier than now.
        for (offset in 0L..7L) {
            val date = start.plusDays(offset)
            for (time in slotsOn(date)) {
                val candidate = date.atTime(time).atZone(after.zone)
                if (candidate.isAfter(after)) return candidate
            }
        }
        return null
    }

    fun dosesPerWeek(): Int = when (frequency) {
        Frequency.DAILY -> 7 * sortedTimes.size
        Frequency.SPECIFIC_DAYS -> Integer.bitCount(daysMask and ALL_DAYS) * sortedTimes.size
        Frequency.AS_NEEDED -> 0
    }
}

/** Whole days the stock lasts at the scheduled rate, or null when the rule has no schedule. */
fun daysOfSupply(stock: Double, dose: Double, rule: DoseRule): Int? {
    val unitsPerWeek = rule.dosesPerWeek() * dose
    if (unitsPerWeek <= 0.0) return null
    return Math.floor(stock.coerceAtLeast(0.0) * 7 / unitsPerWeek + 1e-9).toInt()
}

fun isLowStock(stock: Double, threshold: Int, refillReminder: Boolean): Boolean =
    refillReminder && stock <= threshold

/** Rounds a quantity to 3 decimals so repeated half-doses don't drift (10.3 - 0.5 = 9.8, not 9.800000001). */
fun roundQty(value: Double): Double = Math.round(value * 1000.0) / 1000.0

/** Stock after taking one dose; never below zero. */
fun stockAfterDose(stock: Double, dose: Double): Double = roundQty((stock - dose).coerceAtLeast(0.0))

/** How much one dose actually takes out of [stock]: never more than is left. */
fun amountTaken(stock: Double, dose: Double): Double = roundQty(stock - stockAfterDose(stock, dose))

/**
 * A scheduled medication. Slots before [startMillis] (the moment it was added, less a grace period)
 * are not shown, so an item added at 3 pm doesn't start with a "missed" 8 am dose.
 */
data class ScheduledMed(
    val id: Long,
    val rule: DoseRule,
    val startDate: LocalDate,
    val startMillis: Long = Long.MIN_VALUE,
)

data class Slot(val medId: Long, val time: LocalTime, val epochMillis: Long)

/** Every scheduled dose on [date] for meds that existed by then. */
fun slotsForDate(meds: List<ScheduledMed>, date: LocalDate, zone: ZoneId): List<Slot> =
    meds.filter { !date.isBefore(it.startDate) }
        .flatMap { med ->
            med.rule.slotsOn(date)
                .map { time -> Slot(med.id, time, date.atTime(time).atZone(zone).toInstant().toEpochMilli()) }
                .filter { it.epochMillis >= med.startMillis }
        }
        .sortedBy { it.epochMillis }

/**
 * Pairs one medication's scheduled slots on a day with the doses logged for it that day, and
 * returns slot -> logged slotAt for every slot that counts as taken.
 *
 * A log whose time matches a slot exactly covers that slot. Logs left over (because the reminder
 * time was edited, or the phone moved to another time zone after the dose was logged) cover the
 * remaining slots in time order. This keeps a dose from being shown as not taken, and taken twice.
 */
fun matchTaken(slots: List<Long>, logs: List<Long>): Map<Long, Long> {
    val result = LinkedHashMap<Long, Long>()
    val logSet = logs.toSet()
    val unmatchedSlots = mutableListOf<Long>()
    for (slot in slots.sorted()) {
        if (slot in logSet) result[slot] = slot else unmatchedSlots += slot
    }
    val leftoverLogs = logs.filter { it !in result.values }.distinct().sorted()
    unmatchedSlots.zip(leftoverLogs).forEach { (slot, log) -> result[slot] = log }
    return result
}

data class DayAdherence(val date: LocalDate, val scheduled: Int, val taken: Int) {
    val ratio: Float get() = if (scheduled == 0) 0f else taken.toFloat() / scheduled
}

/** [logsByMed] holds, per medication id, the slotAt values of its logged doses. */
fun adherenceFor(
    meds: List<ScheduledMed>,
    date: LocalDate,
    zone: ZoneId,
    logsByMed: Map<Long, List<Long>>,
): DayAdherence {
    val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val slots = slotsForDate(meds, date, zone)
    val taken = slots.groupBy { it.medId }.entries.sumOf { (medId, medSlots) ->
        val logs = logsByMed[medId].orEmpty().filter { it in from until to }
        matchTaken(medSlots.map { it.epochMillis }, logs).size
    }
    return DayAdherence(date, slots.size, taken)
}

/**
 * Days in a row, ending at [today], where every scheduled dose was taken. Today only counts
 * once it is complete; an unfinished today does not break the streak. Days with nothing
 * scheduled are skipped.
 */
fun currentStreak(today: LocalDate, adherence: (LocalDate) -> DayAdherence, maxDays: Int = 365): Int {
    var streak = 0
    for (i in 0 until maxDays) {
        val day = adherence(today.minusDays(i.toLong()))
        if (day.scheduled == 0) continue
        if (day.taken >= day.scheduled) streak++ else if (i == 0) continue else break
    }
    return streak
}
