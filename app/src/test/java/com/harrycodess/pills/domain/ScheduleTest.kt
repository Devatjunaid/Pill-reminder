package com.harrycodess.pills.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleTest {
    private val zone = ZoneId.of("Europe/London")
    private val saturday = LocalDate.of(2026, 10, 10)
    private fun at(date: LocalDate, h: Int, m: Int = 0) = date.atTime(h, m).atZone(zone)
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test
    fun dailyNextIsLaterToday() {
        val rule = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(20), t(8)))
        assertEquals(at(saturday, 20), rule.nextOccurrence(at(saturday, 9)))
    }

    @Test
    fun dailyRollsToTomorrowAfterLastTime() {
        val rule = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8), t(20)))
        assertEquals(at(saturday.plusDays(1), 8), rule.nextOccurrence(at(saturday, 21)))
    }

    @Test
    fun nextIsStrictlyAfter() {
        val rule = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8)))
        assertEquals(at(saturday.plusDays(1), 8), rule.nextOccurrence(at(saturday, 8)))
    }

    @Test
    fun specificDaysSkipsToNextChosenDay() {
        val mask = DayOfWeek.MONDAY.bit() or DayOfWeek.WEDNESDAY.bit()
        val rule = DoseRule(Frequency.SPECIFIC_DAYS, mask, listOf(t(9)))
        // Saturday -> Monday 12 Oct.
        assertEquals(at(LocalDate.of(2026, 10, 12), 9), rule.nextOccurrence(at(saturday, 10)))
    }

    @Test
    fun weeklyRuleOnSameDayAfterTimeGoesToNextWeek() {
        val rule = DoseRule(Frequency.SPECIFIC_DAYS, DayOfWeek.SATURDAY.bit(), listOf(t(9)))
        assertEquals(at(saturday.plusDays(7), 9), rule.nextOccurrence(at(saturday, 10)))
    }

    @Test
    fun asNeededAndEmptyRulesNeverRemind() {
        assertNull(DoseRule(Frequency.AS_NEEDED, ALL_DAYS, listOf(t(8))).nextOccurrence(at(saturday, 1)))
        assertNull(DoseRule(Frequency.DAILY, ALL_DAYS, emptyList()).nextOccurrence(at(saturday, 1)))
        assertNull(DoseRule(Frequency.SPECIFIC_DAYS, 0, listOf(t(8))).nextOccurrence(at(saturday, 1)))
    }

    @Test
    fun springForwardGapStillProducesAReminder() {
        // 29 March 2026: London clocks jump from 01:00 to 02:00.
        val rule = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(1, 30)))
        val next = rule.nextOccurrence(ZonedDateTime.of(2026, 3, 29, 0, 0, 0, 0, zone))!!
        assertEquals(LocalDate.of(2026, 3, 29), next.toLocalDate())
        assertEquals(2, next.hour)
    }

    @Test
    fun supplyAndLowStock() {
        val twiceDaily = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8), t(20)))
        assertEquals(5, daysOfSupply(stock = 20.0, dose = 2.0, rule = twiceDaily))
        val mwf = DoseRule(Frequency.SPECIFIC_DAYS, DayOfWeek.MONDAY.bit() or DayOfWeek.WEDNESDAY.bit() or DayOfWeek.FRIDAY.bit(), listOf(t(8)))
        assertEquals(14, daysOfSupply(stock = 6.0, dose = 1.0, rule = mwf))
        assertNull(daysOfSupply(10.0, 1.0, DoseRule(Frequency.AS_NEEDED, ALL_DAYS, emptyList())))
        assertTrue(isLowStock(7.0, 7, true))
        assertFalse(isLowStock(7.0, 7, false))
        assertFalse(isLowStock(8.0, 7, true))
        assertEquals(0.0, stockAfterDose(1.0, 2.0), 0.0)
    }

    @Test
    fun halfDosesAndDecimalsDontDrift() {
        val daily = DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8)))
        assertEquals(20, daysOfSupply(stock = 10.0, dose = 0.5, rule = daily))
        var stock = 10.3
        repeat(3) { stock = stockAfterDose(stock, 0.5) }
        assertEquals(8.8, stock, 0.0)
        // Taking a dose with too little left only takes what is there, so undo can't add extra.
        assertEquals(0.5, amountTaken(stock = 0.5, dose = 2.0), 0.0)
        assertEquals(0.0, amountTaken(stock = 0.0, dose = 1.0), 0.0)
    }

    @Test
    fun slotsBeforeTheItemWasAddedAreHidden() {
        val added = at(saturday, 15).toInstant().toEpochMilli()
        val med = ScheduledMed(1, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8), t(20))), saturday, startMillis = added)
        assertEquals(listOf(t(20)), slotsForDate(listOf(med), saturday, zone).map { it.time })
        assertEquals(2, slotsForDate(listOf(med), saturday.plusDays(1), zone).size)
    }

    @Test
    fun exactLogsMatchTheirOwnSlot() {
        assertEquals(mapOf(20L to 20L), matchTaken(slots = listOf(8L, 20L), logs = listOf(20L)))
    }

    @Test
    fun leftoverLogsCoverSlotsAfterATimeChange() {
        // Taken at 8:00, then the reminder moved to 9:00: the 9:00 slot counts as taken.
        assertEquals(mapOf(9L to 8L), matchTaken(slots = listOf(9L, 20L), logs = listOf(8L)))
        // Two slots, two logs at old times: both covered, in time order.
        assertEquals(mapOf(9L to 7L, 21L to 19L), matchTaken(slots = listOf(21L, 9L), logs = listOf(19L, 7L)))
        // More logs than slots never covers more slots than exist.
        assertEquals(1, matchTaken(slots = listOf(9L), logs = listOf(7L, 8L)).size)
    }

    @Test
    fun adherenceSurvivesATimeZoneChange() {
        val karachi = ZoneId.of("Asia/Karachi")
        val med = ScheduledMed(1, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8))), saturday)
        // Logged at 08:00 in Karachi, then the phone moved to London.
        val loggedInKarachi = saturday.atTime(8, 0).atZone(karachi).toInstant().toEpochMilli()
        val day = adherenceFor(listOf(med), saturday, zone, mapOf(1L to listOf(loggedInKarachi)))
        assertEquals(1, day.scheduled)
        assertEquals(1, day.taken)
    }

    @Test
    fun slotsRespectStartDateAndAdherenceCountsTaken() {
        val daily = ScheduledMed(1, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8), t(20))), saturday)
        val later = ScheduledMed(2, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(9))), saturday.plusDays(1))
        val slots = slotsForDate(listOf(daily, later), saturday, zone)
        assertEquals(listOf(1L, 1L), slots.map { it.medId })
        val taken = mapOf(1L to listOf(slots[0].epochMillis))
        val day = adherenceFor(listOf(daily, later), saturday, zone, taken)
        assertEquals(2, day.scheduled)
        assertEquals(1, day.taken)
    }

    @Test
    fun streakIgnoresUnfinishedTodayAndEmptyDays() {
        val today = saturday
        val data = mapOf(
            today to DayAdherence(today, 3, 1),
            today.minusDays(1) to DayAdherence(today.minusDays(1), 2, 2),
            today.minusDays(2) to DayAdherence(today.minusDays(2), 0, 0),
            today.minusDays(3) to DayAdherence(today.minusDays(3), 2, 2),
            today.minusDays(4) to DayAdherence(today.minusDays(4), 2, 1),
        )
        val streak = currentStreak(today, { data[it] ?: DayAdherence(it, 0, 0) }, maxDays = 30)
        assertEquals(2, streak)
    }

    @Test
    fun dayParts() {
        assertEquals(DayPart.MORNING, dayPartOf(t(11, 59)))
        assertEquals(DayPart.AFTERNOON, dayPartOf(t(12)))
        assertEquals(DayPart.EVENING, dayPartOf(t(17)))
    }
}
