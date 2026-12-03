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
        assertEquals(5, daysOfSupply(stock = 20, dose = 2, rule = twiceDaily))
        val mwf = DoseRule(Frequency.SPECIFIC_DAYS, DayOfWeek.MONDAY.bit() or DayOfWeek.WEDNESDAY.bit() or DayOfWeek.FRIDAY.bit(), listOf(t(8)))
        assertEquals(14, daysOfSupply(stock = 6, dose = 1, rule = mwf))
        assertNull(daysOfSupply(10, 1, DoseRule(Frequency.AS_NEEDED, ALL_DAYS, emptyList())))
        assertTrue(isLowStock(7, 7, true))
        assertFalse(isLowStock(7, 7, false))
        assertFalse(isLowStock(8, 7, true))
        assertEquals(0, stockAfterDose(1, 2))
    }

    @Test
    fun slotsRespectStartDateAndAdherenceCountsTaken() {
        val daily = ScheduledMed(1, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(8), t(20))), saturday)
        val later = ScheduledMed(2, DoseRule(Frequency.DAILY, ALL_DAYS, listOf(t(9))), saturday.plusDays(1))
        val slots = slotsForDate(listOf(daily, later), saturday, zone)
        assertEquals(listOf(1L, 1L), slots.map { it.medId })
        val taken = setOf(1L to slots[0].epochMillis)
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
