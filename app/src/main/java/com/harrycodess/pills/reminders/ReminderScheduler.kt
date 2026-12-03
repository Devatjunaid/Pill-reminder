package com.harrycodess.pills.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.harrycodess.pills.PillsApp
import com.harrycodess.pills.data.AppSettings
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.rule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Each medication keeps one pending alarm: its next reminder. When it fires, the receiver shows
 * the notification and schedules the one after. Snoozes and the daily low-stock check use their
 * own alarms.
 */
object ReminderScheduler {
    private const val LOW_STOCK_REQUEST = Int.MAX_VALUE

    private fun doseRequest(medId: Long) = (medId % 1_000_000_000).toInt()
    private fun snoozeRequest(medId: Long) = -doseRequest(medId) - 1

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** Schedules [med]'s next reminder after now, replacing any pending one. */
    fun schedule(context: Context, med: Medication) = scheduleAfter(context, med, System.currentTimeMillis())

    /** Schedules [med]'s first reminder strictly after [afterMillis], or cancels if there is none. */
    fun scheduleAfter(context: Context, med: Medication, afterMillis: Long) {
        val after = Instant.ofEpochMilli(afterMillis).atZone(ZoneId.systemDefault())
        val next = med.rule.nextOccurrence(after)
        if (next == null) {
            cancelPending(context, doseIntent(context, ReminderReceiver.ACTION_DOSE, med.id, 0, doseRequest(med.id)))
            return
        }
        val at = next.toInstant().toEpochMilli()
        setAlarm(context, at, doseIntent(context, ReminderReceiver.ACTION_DOSE, med.id, at, doseRequest(med.id)))
    }

    /** Snoozes are per dose: snoozing one dose no longer replaces another dose's snooze. */
    fun snooze(context: Context, medId: Long, slotAt: Long, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        setAlarm(context, at, slotIntent(context, ReminderReceiver.ACTION_SNOOZE_FIRE, "snooze", medId, slotAt))
    }

    /** "Did you take it?" reminder for a dose that is still not logged [minutes] after its reminder. */
    fun scheduleFollowUp(context: Context, medId: Long, slotAt: Long, attempt: Int, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        setAlarm(context, at, slotIntent(context, ReminderReceiver.ACTION_FOLLOW_UP, "follow-up", medId, slotAt, attempt))
    }

    fun cancelFollowUp(context: Context, medId: Long, slotAt: Long) {
        cancelPending(context, slotIntent(context, ReminderReceiver.ACTION_FOLLOW_UP, "follow-up", medId, slotAt))
    }

    /**
     * Cancels the next reminder. Per-dose snoozes and follow-ups can't be listed, but they check
     * that the medication still exists when they fire and do nothing if it was deleted.
     */
    fun cancel(context: Context, medId: Long) {
        cancelPending(context, doseIntent(context, ReminderReceiver.ACTION_DOSE, medId, 0, doseRequest(medId)))
        // Snooze alarm as stored by version 1.0.2 and earlier.
        cancelPending(context, doseIntent(context, ReminderReceiver.ACTION_SNOOZE_FIRE, medId, 0, snoozeRequest(medId)))
    }

    /** Sets or clears the once-a-day "running low" check. */
    fun scheduleLowStockCheck(context: Context, settings: AppSettings) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_LOW_STOCK_CHECK)
        val pending = PendingIntent.getBroadcast(
            context, LOW_STOCK_REQUEST, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!settings.dailyLowStockReminder) {
            context.getSystemService(AlarmManager::class.java).cancel(pending)
            return
        }
        val now = ZonedDateTime.now()
        var next = LocalDate.now().atTime(settings.lowStockTime).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        setAlarm(context, next.toInstant().toEpochMilli(), pending)
    }

    /** Rebuilds every alarm, e.g. after a reboot, time-zone change or app update. */
    suspend fun rescheduleAll(context: Context) {
        val app = context.applicationContext as PillsApp
        app.repository.allMedications().forEach { schedule(context, it) }
        scheduleLowStockCheck(context, app.settingsStore.current())
    }

    private fun doseIntent(context: Context, action: String, medId: Long, slotAt: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(ReminderReceiver.EXTRA_MED_ID, medId)
            .putExtra(ReminderReceiver.EXTRA_SLOT_AT, slotAt)
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun slotIntent(
        context: Context,
        action: String,
        kind: String,
        medId: Long,
        slotAt: Long,
        attempt: Int = 1,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .setData(ReminderReceiver.doseUri(kind, medId, slotAt))
            .putExtra(ReminderReceiver.EXTRA_MED_ID, medId)
            .putExtra(ReminderReceiver.EXTRA_SLOT_AT, slotAt)
            .putExtra(ReminderReceiver.EXTRA_ATTEMPT, attempt)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun cancelPending(context: Context, pending: PendingIntent) {
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }

    private fun setAlarm(context: Context, atMillis: Long, pending: PendingIntent) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (canScheduleExact(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
                return
            } catch (e: SecurityException) {
                // Permission revoked between the check and the call; fall through to inexact.
            }
        }
        // Without the "Alarms & reminders" permission Android may deliver this a few minutes late.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
    }
}
