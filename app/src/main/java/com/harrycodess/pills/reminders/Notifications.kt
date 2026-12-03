package com.harrycodess.pills.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.harrycodess.pills.MainActivity
import com.harrycodess.pills.R
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.display
import com.harrycodess.pills.data.doseDetail
import com.harrycodess.pills.data.stockAmountText
import com.harrycodess.pills.data.qty
import com.harrycodess.pills.data.supplyText
import java.time.Instant
import java.time.ZoneId

object Notifications {
    const val CHANNEL_DOSES = "dose_reminders"
    const val CHANNEL_STOCK = "low_stock"

    private const val LOW_STOCK_SUMMARY_ID = 1
    private const val TEST_ID = 2

    /**
     * Each dose gets its own notification (tag per medication, id per slot), so a snoozed 8:00
     * dose and the 12:00 reminder of the same item no longer replace each other.
     */
    private fun doseTag(medId: Long) = "dose-$medId"
    private fun doseNotificationId(slotAt: Long) = (slotAt / 60_000L).toInt()
    private fun legacyDoseId(medId: Long) = 100_000 + (medId % 1_000_000).toInt()
    private fun lowStockId(medId: Long) = 2_000_000 + (medId % 1_000_000).toInt()

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DOSES, "Dose reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders at the times you set for each medication"
                enableVibration(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_STOCK, "Low stock", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Alerts when a medication or supplement is running out"
            }
        )
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openAppIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    @SuppressLint("MissingPermission")
    fun showDose(context: Context, med: Medication, slotAt: Long, followUp: Boolean = false) {
        if (!canPost(context)) return
        val time = Instant.ofEpochMilli(slotAt).atZone(ZoneId.systemDefault()).toLocalTime().display()
        val title = if (followUp) "Did you take ${med.name}?" else "Time for ${med.name}"
        val text = if (followUp) "Your $time dose isn't logged yet · ${med.doseDetail()}" else "$time · ${med.doseDetail()}"
        val notification = NotificationCompat.Builder(context, CHANNEL_DOSES)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(ContextCompat.getColor(context, R.color.brand_green))
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, legacyDoseId(med.id)))
            .addAction(0, "Taken", ReminderReceiver.actionIntent(context, ReminderReceiver.ACTION_TAKEN, med.id, slotAt))
            .addAction(0, "Snooze", ReminderReceiver.actionIntent(context, ReminderReceiver.ACTION_SNOOZE, med.id, slotAt))
            .build()
        NotificationManagerCompat.from(context).notify(doseTag(med.id), doseNotificationId(slotAt), notification)
    }

    @SuppressLint("MissingPermission")
    fun showLowStock(context: Context, med: Medication) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_STOCK)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(ContextCompat.getColor(context, R.color.brand_green))
            .setContentTitle("${med.name} is running low")
            .setContentText("Only ${med.stockAmountText()} left · ${med.supplyText()}")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, lowStockId(med.id)))
            .build()
        NotificationManagerCompat.from(context).notify(lowStockId(med.id), notification)
    }

    @SuppressLint("MissingPermission")
    fun showLowStockSummary(context: Context, meds: List<Medication>) {
        if (!canPost(context) || meds.isEmpty()) return
        if (meds.size == 1) return showLowStock(context, meds.first())
        val style = NotificationCompat.InboxStyle()
        meds.forEach { style.addLine("${it.name}: ${it.stock.qty()} left · ${it.supplyText()}") }
        val notification = NotificationCompat.Builder(context, CHANNEL_STOCK)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(ContextCompat.getColor(context, R.color.brand_green))
            .setContentTitle("${meds.size} items are running low")
            .setContentText(meds.joinToString { it.name })
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, LOW_STOCK_SUMMARY_ID))
            .build()
        NotificationManagerCompat.from(context).notify(LOW_STOCK_SUMMARY_ID, notification)
    }

    @SuppressLint("MissingPermission")
    fun showTest(context: Context) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_DOSES)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(ContextCompat.getColor(context, R.color.brand_green))
            .setContentTitle("Reminders are working")
            .setContentText("This is how your dose reminders will look.")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, TEST_ID))
            .build()
        NotificationManagerCompat.from(context).notify(TEST_ID, notification)
    }

    fun cancelDose(context: Context, medId: Long, slotAt: Long) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(doseTag(medId), doseNotificationId(slotAt))
        manager.cancel(legacyDoseId(medId))
    }

    fun cancelLowStock(context: Context, medId: Long) =
        NotificationManagerCompat.from(context).cancel(lowStockId(medId))

    fun cancelForMedication(context: Context, medId: Long) {
        val manager = NotificationManagerCompat.from(context)
        val tag = doseTag(medId)
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.tag == tag }
            .forEach { manager.cancel(tag, it.id) }
        manager.cancel(legacyDoseId(medId))
        manager.cancel(lowStockId(medId))
    }
}
