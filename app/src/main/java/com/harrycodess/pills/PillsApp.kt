package com.harrycodess.pills

import android.app.Application
import com.harrycodess.pills.data.AppDatabase
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.data.SettingsStore
import com.harrycodess.pills.reminders.Notifications
import com.harrycodess.pills.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PillsApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsStore by lazy { SettingsStore(this) }
    val repository by lazy { PillsRepository(this, AppDatabase.create(this), settingsStore) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        // Cheap and idempotent: keeps alarms right even if the system dropped some.
        appScope.launch { ReminderScheduler.rescheduleAll(this@PillsApp) }
    }
}
