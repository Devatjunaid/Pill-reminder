package com.harrycodess.pills.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.isLow
import com.harrycodess.pills.data.scheduled
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.domain.DayAdherence
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.adherenceFor
import com.harrycodess.pills.domain.currentStreak
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId

data class MedAdherence(val med: Medication, val scheduled: Int, val taken: Int)

data class InsightsState(
    val loading: Boolean = true,
    val week: List<DayAdherence> = emptyList(),
    val weekPercent: Int = 0,
    val monthPercent: Int = 0,
    val streak: Int = 0,
    val perMed: List<MedAdherence> = emptyList(),
    val lowStock: List<Medication> = emptyList(),
    val hasSchedule: Boolean = false,
)

private const val HISTORY_DAYS = 30L

class InsightsViewModel(repo: PillsRepository) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now()
    private val from = today.minusDays(HISTORY_DAYS - 1).atStartOfDay(zone).toInstant().toEpochMilli()
    private val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val state: StateFlow<InsightsState> =
        combine(repo.medications, repo.logsBetween(from, to)) { meds, logs ->
            val scheduledMeds = meds.filter { it.frequency != Frequency.AS_NEEDED }
            val scheduled = scheduledMeds.map { it.scheduled(zone) }
            val taken = logs.map { it.medId to it.slotAt }.toSet()
            val days = (0 until HISTORY_DAYS).map { i ->
                adherenceFor(scheduled, today.minusDays(HISTORY_DAYS - 1 - i), zone, taken)
            }
            val byDate = days.associateBy { it.date }
            val week = days.takeLast(7)
            val perMed = scheduledMeds.map { med ->
                val one = listOf(med.scheduled(zone))
                val stats = week.map { adherenceFor(one, it.date, zone, taken) }
                MedAdherence(med, stats.sumOf { it.scheduled }, stats.sumOf { it.taken })
            }.filter { it.scheduled > 0 }
            InsightsState(
                loading = false,
                week = week,
                weekPercent = percent(week),
                monthPercent = percent(days),
                streak = currentStreak(today, { d -> byDate[d] ?: DayAdherence(d, 0, 0) }, HISTORY_DAYS.toInt()),
                perMed = perMed.sortedBy { if (it.scheduled == 0) 1f else it.taken.toFloat() / it.scheduled },
                lowStock = meds.filter { it.isLow },
                hasSchedule = scheduledMeds.isNotEmpty(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsState())

    private fun percent(days: List<DayAdherence>): Int {
        val scheduled = days.sumOf { it.scheduled }
        return if (scheduled == 0) 0 else days.sumOf { it.taken } * 100 / scheduled
    }
}
