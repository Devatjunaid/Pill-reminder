package com.harrycodess.pills.data

import android.content.Context
import androidx.room.withTransaction
import com.harrycodess.pills.domain.isLowStock
import com.harrycodess.pills.domain.stockAfterDose
import com.harrycodess.pills.reminders.Notifications
import com.harrycodess.pills.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow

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

    suspend fun isTaken(medId: Long, slotAt: Long): Boolean = logs.find(medId, slotAt) != null

    /** Inserts or updates [med], then reschedules its reminders. Returns the saved row. */
    suspend fun save(med: Medication): Medication {
        val previous = if (med.id != 0L) meds.get(med.id) else null
        val packSize = if (previous == null || med.stock > previous.stock) {
            maxOf(med.stock, previous?.packSize ?: 0)
        } else {
            maxOf(med.packSize, med.stock)
        }
        val prepared = withLowStockState(med.copy(packSize = packSize))
        val saved = if (prepared.id == 0L) {
            prepared.copy(id = meds.insert(prepared))
        } else {
            meds.update(prepared)
            prepared
        }
        ReminderScheduler.schedule(context, saved)
        if (saved.lowStockNotified && previous?.lowStockNotified != true) {
            Notifications.showLowStock(context, saved)
        }
        return saved
    }

    suspend fun delete(med: Medication) {
        ReminderScheduler.cancel(context, med.id)
        Notifications.cancelForMedication(context, med.id)
        meds.delete(med)
    }

    /** Logs a dose and takes it out of stock. Does nothing if that slot is already logged. */
    suspend fun markTaken(medId: Long, slotAt: Long, takenAt: Long = System.currentTimeMillis()) {
        val lowMed = db.withTransaction {
            val med = meds.get(medId) ?: return@withTransaction null
            val inserted = logs.insert(DoseLog(medId = medId, slotAt = slotAt, takenAt = takenAt, amount = med.dose))
            if (inserted == -1L) return@withTransaction null
            val updated = withLowStockState(med.copy(stock = stockAfterDose(med.stock, med.dose)))
            meds.update(updated)
            // Only the dose that crosses the threshold notifies; later doses stay quiet.
            if (updated.lowStockNotified && !med.lowStockNotified) updated else null
        }
        Notifications.cancelDose(context, medId)
        lowMed?.let { Notifications.showLowStock(context, it) }
    }

    /** Removes a logged dose and puts it back in stock. */
    suspend fun undoTaken(medId: Long, slotAt: Long) {
        db.withTransaction {
            val med = meds.get(medId) ?: return@withTransaction
            val log = logs.find(medId, slotAt) ?: return@withTransaction
            logs.delete(medId, slotAt)
            meds.update(withLowStockState(med.copy(stock = med.stock + log.amount)))
        }
    }

    suspend fun refill(medId: Long, amount: Int) {
        if (amount <= 0) return
        val med = meds.get(medId) ?: return
        val stock = med.stock + amount
        meds.update(withLowStockState(med.copy(stock = stock, packSize = stock)))
    }

    /**
     * Records whether [med] is low on stock. A change from false to true is when the
     * "running low" notification goes out; callers compare old and new rows and post it.
     */
    private fun withLowStockState(med: Medication): Medication =
        med.copy(lowStockNotified = isLowStock(med.stock, med.lowThreshold, med.refillReminder))
}
