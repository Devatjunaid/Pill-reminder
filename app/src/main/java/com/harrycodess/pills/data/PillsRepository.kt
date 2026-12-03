package com.harrycodess.pills.data

import android.content.Context
import androidx.room.withTransaction
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.amountTaken
import com.harrycodess.pills.domain.isLowStock
import com.harrycodess.pills.domain.matchTaken
import com.harrycodess.pills.domain.roundQty
import com.harrycodess.pills.domain.slotsForDate
import com.harrycodess.pills.reminders.Notifications
import com.harrycodess.pills.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId

class PillsRepository(
    private val context: Context,
    private val db: AppDatabase,
    val settingsStore: SettingsStore,
) {
    private val meds = db.medications()
    private val logs = db.doseLogs()

    val medications: Flow<List<Medication>> = meds.observeAll()

    fun logsBetween(fromMillis: Long, toMillis: Long): Flow<List<DoseLog>> =
        logs.observeBetween(fromMillis, toMillis)

    suspend fun getMedication(id: Long): Medication? = meds.get(id)

    suspend fun allMedications(): List<Medication> = meds.getAll()

    suspend fun lowStockMedications(): List<Medication> = meds.getAll().filter { it.isLow }

    /** True when the dose at [slotAt] counts as taken, including a dose logged before a time or time-zone change. */
    suspend fun isTaken(medId: Long, slotAt: Long): Boolean {
        val med = meds.get(medId) ?: return false
        return isCovered(med, slotAt)
    }

    private suspend fun isCovered(med: Medication, slotAt: Long): Boolean {
        if (logs.find(med.id, slotAt) != null) return true
        if (med.frequency == Frequency.AS_NEEDED) return false
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(slotAt).atZone(zone).toLocalDate()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val slots = slotsForDate(listOf(med.scheduled(zone)), date, zone).map { it.epochMillis }
        val dayLogs = logs.forMedicationBetween(med.id, from, to).map { it.slotAt }
        return slotAt in matchTaken(slots, dayLogs)
    }

    /** Inserts or updates [med], then reschedules its reminders. Returns the saved row. */
    suspend fun save(med: Medication): Medication {
        val previous = if (med.id != 0L) meds.get(med.id) else null
        val packSize = if (previous == null || med.stock > previous.stock) {
            maxOf(med.stock, previous?.packSize ?: 0.0)
        } else {
            maxOf(med.packSize, med.stock)
        }
        val prepared = withLowStockState(med.copy(stock = roundQty(med.stock), packSize = roundQty(packSize)))
        val saved = if (prepared.id == 0L) {
            prepared.copy(id = meds.insert(prepared))
        } else {
            meds.update(prepared)
            prepared
        }
        ReminderScheduler.schedule(context, saved)
        if (saved.lowStockNotified && previous?.lowStockNotified != true) {
            Notifications.showLowStock(context, saved)
        } else if (!saved.lowStockNotified) {
            Notifications.cancelLowStock(context, saved.id)
        }
        return saved
    }

    suspend fun delete(med: Medication) {
        ReminderScheduler.cancel(context, med.id)
        Notifications.cancelForMedication(context, med.id)
        meds.delete(med)
    }

    /**
     * Logs a dose and takes it out of stock. Does nothing if that slot already counts as taken,
     * so the same dose can't come off the stock twice.
     */
    suspend fun markTaken(medId: Long, slotAt: Long, takenAt: Long = System.currentTimeMillis()) {
        val lowMed = db.withTransaction {
            val med = meds.get(medId) ?: return@withTransaction null
            if (isCovered(med, slotAt)) return@withTransaction null
            // Record what really came out of stock, so undo can't add pills that were never there.
            val amount = amountTaken(med.stock, med.dose)
            val inserted = logs.insert(DoseLog(medId = medId, slotAt = slotAt, takenAt = takenAt, amount = amount))
            if (inserted == -1L) return@withTransaction null
            val updated = withLowStockState(med.copy(stock = roundQty(med.stock - amount)))
            meds.update(updated)
            // Only the dose that crosses the threshold notifies; later doses stay quiet.
            if (updated.lowStockNotified && !med.lowStockNotified) updated else null
        }
        Notifications.cancelDose(context, medId, slotAt)
        lowMed?.let { Notifications.showLowStock(context, it) }
    }

    /** Removes the dose logged at [loggedSlotAt] and puts what it took back in stock. */
    suspend fun undoTaken(medId: Long, loggedSlotAt: Long) {
        val updated = db.withTransaction {
            val med = meds.get(medId) ?: return@withTransaction null
            val log = logs.find(medId, loggedSlotAt) ?: return@withTransaction null
            logs.delete(medId, loggedSlotAt)
            withLowStockState(med.copy(stock = roundQty(med.stock + log.amount))).also { meds.update(it) }
        }
        if (updated != null && !updated.lowStockNotified) Notifications.cancelLowStock(context, medId)
    }

    suspend fun refill(medId: Long, amount: Double) {
        if (amount <= 0) return
        val med = meds.get(medId) ?: return
        val stock = roundQty(med.stock + amount)
        val updated = withLowStockState(med.copy(stock = stock, packSize = stock))
        meds.update(updated)
        if (!updated.lowStockNotified) Notifications.cancelLowStock(context, medId)
    }

    /** Snapshot of logged doses in a range, for reports. */
    suspend fun logsSnapshot(fromMillis: Long, toMillis: Long): List<DoseLog> =
        logs.observeBetween(fromMillis, toMillis).first()

    /**
     * Records whether [med] is low on stock. A change from false to true is when the
     * "running low" notification goes out; callers compare old and new rows and post it.
     */
    private fun withLowStockState(med: Medication): Medication =
        med.copy(lowStockNotified = isLowStock(med.stock, med.lowThreshold, med.refillReminder))
}
