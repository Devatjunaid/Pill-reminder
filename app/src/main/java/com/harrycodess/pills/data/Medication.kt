package com.harrycodess.pills.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.harrycodess.pills.domain.ALL_DAYS
import com.harrycodess.pills.domain.DoseRule
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.MealTiming
import com.harrycodess.pills.domain.MedForm
import com.harrycodess.pills.domain.MedKind
import com.harrycodess.pills.domain.ScheduledMed
import com.harrycodess.pills.domain.daysOfSupply
import com.harrycodess.pills.domain.isLowStock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: MedKind = MedKind.SUPPLEMENT,
    val form: MedForm = MedForm.TABLET,
    val strength: String = "",
    /** Units taken per intake: tablets, capsules, ml, ... */
    val dose: Int = 1,
    val frequency: Frequency = Frequency.DAILY,
    val daysMask: Int = ALL_DAYS,
    val times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val meal: MealTiming = MealTiming.ANY,
    val stock: Int = 0,
    /** Largest stock seen since the last refill; the cabinet's progress bar is stock / packSize. */
    val packSize: Int = 0,
    val refillReminder: Boolean = true,
    val lowThreshold: Int = 7,
    /** Set once the "running low" notification has fired, cleared when stock goes back up. */
    val lowStockNotified: Boolean = false,
    val colorIndex: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

// Derived values live outside the entity so Room never mistakes them for columns.

val Medication.rule: DoseRule get() = DoseRule(frequency, daysMask, times)

val Medication.isLow: Boolean get() = isLowStock(stock, lowThreshold, refillReminder)

val Medication.daysLeft: Int? get() = daysOfSupply(stock, dose, rule)

fun Medication.scheduled(zone: ZoneId = ZoneId.systemDefault()) =
    ScheduledMed(id, rule, Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate())
