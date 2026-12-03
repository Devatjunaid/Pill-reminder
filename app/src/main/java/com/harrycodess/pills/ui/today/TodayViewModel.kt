package com.harrycodess.pills.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harrycodess.pills.data.DoseLog
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.scheduled
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.domain.DayPart
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.dayPartOf
import com.harrycodess.pills.domain.slotsForDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class DoseItem(
    val med: Medication,
    val time: LocalTime,
    val slotAt: Long,
    val taken: Boolean,
    val overdue: Boolean,
)

data class DoseGroup(val part: DayPart, val items: List<DoseItem>)

data class TodayState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val week: List<LocalDate> = emptyList(),
    val groups: List<DoseGroup> = emptyList(),
    val asNeeded: List<Medication> = emptyList(),
    val asNeededTakenToday: Map<Long, Int> = emptyMap(),
    val taken: Int = 0,
    val total: Int = 0,
    val next: DoseItem? = null,
    val hasMedications: Boolean = false,
    val canTake: Boolean = true,
) {
    val isToday: Boolean get() = date == LocalDate.now()
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val repo: PillsRepository) : ViewModel() {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val selected = MutableStateFlow(LocalDate.now())

    /** Ticks every minute so "overdue" and the day roll over without user action. */
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    private val logsForDay = selected.flatMapLatest { date ->
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        repo.logsBetween(from, to)
    }

    val state: StateFlow<TodayState> =
        combine(repo.medications, logsForDay, selected, clock) { meds, logs, date, now ->
            build(meds, logs, date, now)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    fun select(date: LocalDate) {
        selected.value = date
    }

    fun toggle(item: DoseItem) = viewModelScope.launch {
        if (item.taken) repo.undoTaken(item.med.id, item.slotAt) else repo.markTaken(item.med.id, item.slotAt)
    }

    fun takeAsNeeded(med: Medication) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        repo.markTaken(med.id, now, now)
    }

    private fun build(meds: List<Medication>, logs: List<DoseLog>, date: LocalDate, now: Long): TodayState {
        val today = LocalDate.now()
        val takenSlots = logs.map { it.medId to it.slotAt }.toSet()
        val byId = meds.associateBy { it.id }
        val scheduled = meds.filter { it.frequency != Frequency.AS_NEEDED }.map { it.scheduled(zone) }
        val items = slotsForDate(scheduled, date, zone).mapNotNull { slot ->
            val med = byId[slot.medId] ?: return@mapNotNull null
            val taken = (slot.medId to slot.epochMillis) in takenSlots
            DoseItem(med, slot.time, slot.epochMillis, taken, overdue = !taken && slot.epochMillis < now)
        }
        val groups = items.groupBy { dayPartOf(it.time) }
            .toSortedMap()
            .map { (part, list) -> DoseGroup(part, list) }
        val asNeeded = meds.filter { it.frequency == Frequency.AS_NEEDED }
        val scheduledSlotKeys = items.map { it.med.id to it.slotAt }.toSet()
        val asNeededCounts = logs
            .filter { (it.medId to it.slotAt) !in scheduledSlotKeys }
            .groupingBy { it.medId }
            .eachCount()
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return TodayState(
            loading = false,
            date = date,
            week = (0L..6L).map { monday.plusDays(it) },
            groups = groups,
            asNeeded = asNeeded,
            asNeededTakenToday = asNeededCounts,
            taken = items.count { it.taken },
            total = items.size,
            next = if (date == today) items.firstOrNull { !it.taken && it.slotAt >= now } ?: items.firstOrNull { !it.taken } else null,
            hasMedications = meds.isNotEmpty(),
            canTake = !date.isAfter(today),
        )
    }
}
