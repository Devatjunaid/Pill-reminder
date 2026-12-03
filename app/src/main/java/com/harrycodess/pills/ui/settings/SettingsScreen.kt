package com.harrycodess.pills.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harrycodess.pills.BuildConfig
import com.harrycodess.pills.PillsApp
import com.harrycodess.pills.ads.Ads
import com.harrycodess.pills.data.AppSettings
import com.harrycodess.pills.data.display
import com.harrycodess.pills.reminders.Notifications
import com.harrycodess.pills.reminders.ReminderScheduler
import com.harrycodess.pills.ui.findActivity
import com.harrycodess.pills.ui.openExactAlarmSettings
import com.harrycodess.pills.ui.openNotificationSettings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as PillsApp
    val settings by app.settingsStore.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()

    var notificationsOn by remember { mutableStateOf(Notifications.canPost(context)) }
    var exactOn by remember { mutableStateOf(ReminderScheduler.canScheduleExact(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsOn = Notifications.canPost(context)
        exactOn = ReminderScheduler.canScheduleExact(context)
    }
    var pickingTime by remember { mutableStateOf(false) }

    fun update(transform: (AppSettings) -> AppSettings) = scope.launch {
        app.settingsStore.update(transform)
        ReminderScheduler.scheduleLowStockCheck(context, app.settingsStore.current())
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        Group("Reminders") {
            ActionRow(
                title = "Notifications",
                subtitle = if (notificationsOn) "On" else "Off — reminders can't reach you",
                action = if (notificationsOn) "Manage" else "Turn on",
                onClick = { context.openNotificationSettings() },
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Divider()
                ActionRow(
                    title = "Exact reminder times",
                    subtitle = if (exactOn) "Allowed" else "Not allowed — reminders may be a few minutes late",
                    action = if (exactOn) null else "Allow",
                    onClick = { context.openExactAlarmSettings() },
                )
            }
            Divider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Snooze length", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { minutes ->
                        FilterChip(
                            selected = settings.snoozeMinutes == minutes,
                            onClick = { update { it.copy(snoozeMinutes = minutes) } },
                            label = { Text("$minutes min") },
                        )
                    }
                }
            }
            Divider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Remind again if not taken", style = MaterialTheme.typography.titleSmall)
                Text(
                    "If a dose isn't marked as taken, ask again after a while.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { minutes ->
                        FilterChip(
                            selected = settings.followUpMinutes == minutes,
                            onClick = { update { it.copy(followUpMinutes = minutes) } },
                            label = { Text(if (minutes == 0) "Off" else "$minutes min") },
                        )
                    }
                }
                if (settings.followUpMinutes > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Up to", style = MaterialTheme.typography.bodyMedium)
                        listOf(1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = settings.followUpCount == count,
                                onClick = { update { it.copy(followUpCount = count) } },
                                label = { Text(if (count == 1) "once" else "$count times") },
                            )
                        }
                    }
                }
            }
            Divider()
            ActionRow(
                title = "Send a test notification",
                subtitle = "Check that reminders show up on this phone",
                action = "Send",
                onClick = { Notifications.showTest(context) },
            )
        }

        Group("Low stock") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Daily low-stock reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Once a day, list everything that is running low",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.dailyLowStockReminder,
                    onCheckedChange = { on -> update { it.copy(dailyLowStockReminder = on) } },
                )
            }
            if (settings.dailyLowStockReminder) {
                Divider()
                ActionRow(
                    title = "Reminder time",
                    subtitle = settings.lowStockTime.display(),
                    action = "Change",
                    onClick = { pickingTime = true },
                )
            }
            Divider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Default alert level for new items", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 7, 10, 14).forEach { n ->
                        FilterChip(
                            selected = settings.defaultLowThreshold == n,
                            onClick = { update { it.copy(defaultLowThreshold = n) } },
                            label = { Text("$n left") },
                        )
                    }
                }
            }
        }

        Group("About") {
            if (Ads.privacyOptionsRequired(context)) {
                ActionRow(
                    title = "Ad privacy choices",
                    subtitle = "Change how ads use your data",
                    action = "Open",
                    onClick = { context.findActivity()?.let { Ads.showPrivacyOptions(it) } },
                )
                Divider()
            }
            ActionRow(title = "Version", subtitle = BuildConfig.VERSION_NAME, action = null, onClick = {})
        }

        Text(
            "This app helps you keep track of what you take. It is not medical advice; " +
                "check with your doctor or pharmacist about doses.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (pickingTime) {
        val state = rememberTimePickerState(
            initialHour = settings.lowStockTime.hour,
            initialMinute = settings.lowStockTime.minute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Low-stock reminder time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    update { it.copy(lowStockMinuteOfDay = state.hour * 60 + state.minute) }
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun ActionRow(title: String, subtitle: String, action: String?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (action != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) {
            TextButton(onClick = onClick) { Text(action) }
        }
    }
}
