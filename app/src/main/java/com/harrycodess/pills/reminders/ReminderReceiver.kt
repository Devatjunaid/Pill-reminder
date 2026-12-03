package com.harrycodess.pills.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                    ACTION_DOSE, ACTION_SNOOZE_FIRE -> {
                        val med = repo.getMedication(medId) ?: return@launch
                        if (!repo.isTaken(medId, slotAt)) Notifications.showDose(context, med, slotAt)
                        if (intent.action == ACTION_DOSE) {
                            // If the alarm came late, skip ahead instead of firing every missed slot.
                            ReminderScheduler.scheduleAfter(context, med, maxOf(slotAt, System.currentTimeMillis()))
                        }
                    }
                    ACTION_TAKEN -> repo.markTaken(medId, slotAt)
                    ACTION_SNOOZE -> {
                        Notifications.cancelDose(context, medId)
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
        const val ACTION_TAKEN = "com.harrycodess.pills.action.TAKEN"
        const val ACTION_SNOOZE = "com.harrycodess.pills.action.SNOOZE"
        const val ACTION_LOW_STOCK_CHECK = "com.harrycodess.pills.action.LOW_STOCK_CHECK"
        const val EXTRA_MED_ID = "med_id"
        const val EXTRA_SLOT_AT = "slot_at"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** PendingIntent for a notification button ("Taken" or "Snooze"). */
        fun actionIntent(context: Context, action: String, medId: Long, slotAt: Long): PendingIntent {
            val intent = Intent(context, ReminderReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_MED_ID, medId)
                .putExtra(EXTRA_SLOT_AT, slotAt)
            val base = (medId % 100_000_000).toInt() * 4
            val requestCode = base + if (action == ACTION_TAKEN) 1 else 2
            return PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
