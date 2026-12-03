package com.harrycodess.pills.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.data.doseDetail
import com.harrycodess.pills.data.isLow
import com.harrycodess.pills.data.scheduleText
import com.harrycodess.pills.data.scheduled
import com.harrycodess.pills.data.stockAmountText
import com.harrycodess.pills.data.supplyText
import com.harrycodess.pills.domain.DayAdherence
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.adherenceFor
import com.harrycodess.pills.domain.currentStreak
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

data class MedAdherence(val med: Medication, val scheduled: Int, val taken: Int) {
    val percent: Int get() = if (scheduled == 0) 0 else taken * 100 / scheduled
}

data class InsightsState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    /** The last 30 days, oldest first. */
    val days: List<DayAdherence> = emptyList(),
    val week: List<DayAdherence> = emptyList(),
    val weekPercent: Int = 0,
    val monthPercent: Int = 0,
    val streak: Int = 0,
    val perMed: List<MedAdherence> = emptyList(),
    val perMedMonth: List<MedAdherence> = emptyList(),
    val asNeededMonth: List<Pair<Medication, Int>> = emptyList(),
    val lowStock: List<Medication> = emptyList(),
    val hasSchedule: Boolean = false,
)

private const val HISTORY_DAYS = 30L
private const val REPORT_DAILY_DAYS = 14

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModel(repo: PillsRepository) : ViewModel() {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Re-checks the date every minute, so the screen moves on after midnight. */
    private val todayFlow = flow {
        while (true) {
            emit(LocalDate.now())
            delay(60_000)
        }
    }.distinctUntilChanged()

    val state: StateFlow<InsightsState> = todayFlow.flatMapLatest { today ->
        val from = today.minusDays(HISTORY_DAYS - 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        combine(repo.medications, repo.logsBetween(from, to)) { meds, logs ->
            val scheduledMeds = meds.filter { it.frequency != Frequency.AS_NEEDED }
            val scheduled = scheduledMeds.map { it.scheduled(zone) }
            val logsByMed = logs.groupBy({ it.medId }, { it.slotAt })
            val days = (0 until HISTORY_DAYS).map { i ->
                adherenceFor(scheduled, today.minusDays(HISTORY_DAYS - 1 - i), zone, logsByMed)
            }
            val byDate = days.associateBy { it.date }
            val week = days.takeLast(7)

            fun perMedOver(range: List<DayAdherence>) = scheduledMeds.map { med ->
                val one = listOf(med.scheduled(zone))
                val stats = range.map { adherenceFor(one, it.date, zone, logsByMed) }
                MedAdherence(med, stats.sumOf { it.scheduled }, stats.sumOf { it.taken })
            }.filter { it.scheduled > 0 }.sortedBy { it.taken.toFloat() / it.scheduled }

            val logCounts = logs.groupingBy { it.medId }.eachCount()
            InsightsState(
                loading = false,
                today = today,
                days = days,
                week = week,
                weekPercent = percent(week),
                monthPercent = percent(days),
                streak = currentStreak(today, { d -> byDate[d] ?: DayAdherence(d, 0, 0) }, HISTORY_DAYS.toInt()),
                perMed = perMedOver(week),
                perMedMonth = perMedOver(days),
                asNeededMonth = meds.filter { it.frequency == Frequency.AS_NEEDED }
                    .map { it to (logCounts[it.id] ?: 0) }
                    .filter { it.second > 0 },
                lowStock = meds.filter { it.isLow },
                hasSchedule = scheduledMeds.isNotEmpty(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsState())

    /** A plain-text adherence report to share with a doctor, pharmacist or carer. */
    fun reportText(appName: String): String {
        val s = state.value
        val locale = Locale.getDefault()
        val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", locale)
        val first = s.days.firstOrNull()?.date ?: s.today.minusDays(HISTORY_DAYS - 1)
        return buildString {
            appendLine("$appName: adherence report")
            appendLine("${first.format(dateFormat)} to ${s.today.format(dateFormat)} (last $HISTORY_DAYS days)")
            appendLine()
            appendLine("Overall")
            appendLine("• Last 7 days: ${s.weekPercent}% of scheduled doses taken")
            appendLine("• Last $HISTORY_DAYS days: ${s.monthPercent}% (${s.days.sumOf { it.taken }} of ${s.days.sumOf { it.scheduled }})")
            appendLine("• Current streak: ${if (s.streak == 1) "1 day" else "${s.streak} days"}")
            if (s.perMedMonth.isNotEmpty()) {
                appendLine()
                appendLine("By item (last $HISTORY_DAYS days)")
                s.perMedMonth.sortedBy { it.med.name.lowercase() }.forEach { row ->
                    appendLine("• ${row.med.name} (${row.med.doseDetail()}, ${row.med.scheduleText()}): ${row.taken} of ${row.scheduled} taken, ${row.percent}%")
                }
            }
            if (s.asNeededMonth.isNotEmpty()) {
                appendLine()
                appendLine("As needed (last $HISTORY_DAYS days)")
                s.asNeededMonth.forEach { (med, count) ->
                    appendLine("• ${med.name} (${med.doseDetail()}): taken ${if (count == 1) "once" else "$count times"}")
                }
            }
            val recent = s.days.takeLast(REPORT_DAILY_DAYS).filter { it.scheduled > 0 }.reversed()
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("Day by day (last $REPORT_DAILY_DAYS days)")
                recent.forEach { day ->
                    val mark = if (day.taken >= day.scheduled) "✓" else "✗"
                    appendLine("$mark ${day.date.format(dayFormat)}: ${day.taken} of ${day.scheduled} taken")
                }
            }
            if (s.lowStock.isNotEmpty()) {
                appendLine()
                appendLine("Running low")
                s.lowStock.forEach { appendLine("• ${it.name}: ${it.stockAmountText()} left, ${it.supplyText().lowercase()}") }
            }
            appendLine()
            append("Recorded in $appName. This is a personal log, not medical advice.")
        }
    }

    private fun percent(days: List<DayAdherence>): Int {
        val scheduled = days.sumOf { it.scheduled }
        return if (scheduled == 0) 0 else days.sumOf { it.taken } * 100 / scheduled
    }
}
