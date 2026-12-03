package com.harrycodess.pills.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.harrycodess.pills.PillsApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as PillsApp
        val medId = intent.getLongExtra(EXTRA_MED_ID, -1)
        val slotAt = intent.getLongExtra(EXTRA_SLOT_AT, 0)
        val pending = goAsync()
        scope.launch {
            try {
                val repo = app.repository
                when (intent.action) {
                    ACTION_DOSE -> {
                        val med = repo.getMedication(medId) ?: return@launch
                        if (!repo.isTaken(medId, slotAt)) {
                            Notifications.showDose(context, med, slotAt)
                            val settings = app.settingsStore.current()
                            if (settings.followUpMinutes > 0 && settings.followUpCount > 0) {
                                ReminderScheduler.scheduleFollowUp(context, medId, slotAt, attempt = 1, settings.followUpMinutes)
                            }
                        }
                        // If the alarm came late, skip ahead instead of firing every missed slot.
                        ReminderScheduler.scheduleAfter(context, med, maxOf(slotAt, System.currentTimeMillis()))
                    }
                    ACTION_SNOOZE_FIRE -> {
                        val med = repo.getMedication(medId) ?: return@launch
                        if (!repo.isTaken(medId, slotAt)) Notifications.showDose(context, med, slotAt)
                    }
                    ACTION_FOLLOW_UP -> {
                        val med = repo.getMedication(medId) ?: return@launch
                        if (repo.isTaken(medId, slotAt)) return@launch
                        Notifications.showDose(context, med, slotAt, followUp = true)
                        val settings = app.settingsStore.current()
                        val attempt = intent.getIntExtra(EXTRA_ATTEMPT, 1)
                        if (settings.followUpMinutes > 0 && attempt < settings.followUpCount) {
                            ReminderScheduler.scheduleFollowUp(context, medId, slotAt, attempt + 1, settings.followUpMinutes)
                        }
                    }
                    ACTION_TAKEN -> {
                        ReminderScheduler.cancelFollowUp(context, medId, slotAt)
                        repo.markTaken(medId, slotAt)
                    }
                    ACTION_SNOOZE -> {
                        Notifications.cancelDose(context, medId, slotAt)
                        // The user chose when to be reminded; drop the automatic follow-up.
                        ReminderScheduler.cancelFollowUp(context, medId, slotAt)
                        val minutes = app.settingsStore.current().snoozeMinutes
                        ReminderScheduler.snooze(context, medId, slotAt, minutes)
                    }
                    ACTION_LOW_STOCK_CHECK -> {
                        Notifications.showLowStockSummary(context, repo.lowStockMedications())
                        ReminderScheduler.scheduleLowStockCheck(context, app.settingsStore.current())
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DOSE = "com.harrycodess.pills.action.DOSE"
        const val ACTION_SNOOZE_FIRE = "com.harrycodess.pills.action.SNOOZE_FIRE"
        const val ACTION_FOLLOW_UP = "com.harrycodess.pills.action.FOLLOW_UP"
        const val ACTION_TAKEN = "com.harrycodess.pills.action.TAKEN"
        const val ACTION_SNOOZE = "com.harrycodess.pills.action.SNOOZE"
        const val ACTION_LOW_STOCK_CHECK = "com.harrycodess.pills.action.LOW_STOCK_CHECK"
        const val EXTRA_MED_ID = "med_id"
        const val EXTRA_SLOT_AT = "slot_at"
        const val EXTRA_ATTEMPT = "attempt"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** A data URI unique to one dose, so each dose gets its own PendingIntent. */
        fun doseUri(kind: String, medId: Long, slotAt: Long): Uri = Uri.parse("pills://$kind/$medId/$slotAt")

        /** PendingIntent for a notification button ("Taken" or "Snooze") of one dose. */
        fun actionIntent(context: Context, action: String, medId: Long, slotAt: Long): PendingIntent {
            val intent = Intent(context, ReminderReceiver::class.java)
                .setAction(action)
                .setData(doseUri(if (action == ACTION_TAKEN) "taken" else "snooze-tap", medId, slotAt))
                .putExtra(EXTRA_MED_ID, medId)
                .putExtra(EXTRA_SLOT_AT, slotAt)
            return PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
