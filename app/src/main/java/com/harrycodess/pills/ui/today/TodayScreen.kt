package com.harrycodess.pills.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.display
import com.harrycodess.pills.data.doseDetail
import com.harrycodess.pills.reminders.Notifications
import com.harrycodess.pills.reminders.ReminderScheduler
import com.harrycodess.pills.ui.EmptyState
import com.harrycodess.pills.ui.NoticeCard
import com.harrycodess.pills.ui.PillBadge
import com.harrycodess.pills.ui.appViewModel
import com.harrycodess.pills.ui.openExactAlarmSettings
import com.harrycodess.pills.ui.openNotificationSettings
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(onAdd: () -> Unit, onEdit: (Long) -> Unit) {
    val vm = appViewModel { TodayViewModel(it.repository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Re-read permission state whenever the user comes back from system settings.
    var notificationsOn by remember { mutableStateOf(Notifications.canPost(context)) }
    var exactOn by remember { mutableStateOf(ReminderScheduler.canScheduleExact(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsOn = Notifications.canPost(context)
        exactOn = ReminderScheduler.canScheduleExact(context)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Header(state.date) }
            if (state.hasMedications && !notificationsOn) {
                item {
                    NoticeCard(
                        icon = Icons.Outlined.NotificationsOff,
                        text = "Notifications are off, so reminders can't reach you.",
                        actionLabel = "Turn on",
                        onAction = { context.openNotificationSettings() },
                        warning = true,
                    )
                }
            } else if (state.hasMedications && !exactOn) {
                item {
                    NoticeCard(
                        icon = Icons.Outlined.AlarmOn,
                        text = "Allow alarms so reminders arrive at the exact minute.",
                        actionLabel = "Allow",
                        onAction = { context.openExactAlarmSettings() },
                    )
                }
            }
            if (!state.loading && !state.hasMedications) {
                item {
                    EmptyState(
                        title = "Nothing scheduled yet",
                        body = "Add your pills and supplements to get reminders and keep count of what's left.",
                    ) {
                        Button(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) { Text("Add your first one") }
                    }
                }
                return@LazyColumn
            }
            item { ProgressCard(state) }
            item { WeekStrip(state.week, state.date, onSelect = vm::select) }
            if (state.total == 0 && !state.loading) {
                item {
                    Text(
                        "No scheduled doses on this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            state.groups.forEach { group ->
                item(key = "h-${group.part}") {
                    Text(group.part.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                }
                items(group.items, key = { "${it.med.id}-${it.slotAt}" }) { item ->
                    DoseRow(
                        item = item,
                        canTake = state.canTake,
                        onToggle = { vm.toggle(item) },
                        onOpen = { onEdit(item.med.id) },
                    )
                }
            }
            if (state.isToday && state.asNeeded.isNotEmpty()) {
                item(key = "h-prn") {
                    Text("As needed", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                }
                items(state.asNeeded, key = { "prn-${it.id}" }) { med ->
                    AsNeededRow(
                        med = med,
                        takenToday = state.asNeededTakenToday[med.id] ?: 0,
                        onTake = { vm.takeAsNeeded(med) },
                        onOpen = { onEdit(med.id) },
                    )
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add medication")
        }
    }
}

@Composable
private fun Header(date: LocalDate) {
    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(greeting, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun ProgressCard(state: TodayState) {
    val ratio = if (state.total == 0) 0f else state.taken.toFloat() / state.total
    val percent = (ratio * 100).toInt()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val subtitle = when {
        state.total == 0 -> "No doses scheduled"
        state.taken == state.total -> "All done. Nice work!"
        else -> state.next?.let { "Next: ${it.med.name} at ${it.time.display()}" }
            ?: "${state.total - state.taken} left on this day"
    }
    Surface(color = primary, contentColor = onPrimary, shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(84.dp).semantics { contentDescription = "$percent percent of doses taken" },
            ) {
                Canvas(Modifier.size(84.dp)) {
                    val stroke = 9.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(onPrimary.copy(alpha = 0.22f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                    drawArc(onPrimary, -90f, 360f * ratio, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Text("$percent%", style = MaterialTheme.typography.titleMedium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${state.taken} of ${state.total} doses taken", style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = onPrimary.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
private fun WeekStrip(week: List<LocalDate>, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        week.forEach { day ->
            val isSelected = day == selected
            val container = if (isSelected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surfaceContainerLowest
            val content = if (isSelected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
            Surface(
                onClick = { onSelect(day) },
                color = container,
                contentColor = content,
                shape = RoundedCornerShape(16.dp),
                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) content.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("${day.dayOfMonth}", style = MaterialTheme.typography.titleMedium)
                    if (day == today && !isSelected) {
                        Box(
                            Modifier.padding(top = 2.dp).size(4.dp).background(content, CircleShape)
                                .semantics { contentDescription = "Today" }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MedCard(onOpen: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        content()
    }
}

@Composable
private fun DoseRow(item: DoseItem, canTake: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    MedCard(onOpen) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PillBadge(item.med.colorIndex)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.med.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${item.time.display()} · ${item.med.doseDetail()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.overdue) {
                    Text("Missed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            TakeButton(taken = item.taken, enabled = canTake, name = item.med.name, onClick = onToggle)
        }
    }
}

@Composable
private fun AsNeededRow(med: Medication, takenToday: Int, onTake: () -> Unit, onOpen: () -> Unit) {
    MedCard(onOpen) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PillBadge(med.colorIndex)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(med.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val taken = if (takenToday == 0) "Not taken today" else "Taken $takenToday× today"
                Text(
                    "${med.doseDetail()} · $taken",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onTake,
                enabled = med.stock > 0,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.heightIn(min = 44.dp),
            ) { Text("Take") }
        }
    }
}

@Composable
private fun TakeButton(taken: Boolean, enabled: Boolean, name: String, onClick: () -> Unit) {
    if (taken) {
        Button(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = "$name taken. Tap to undo." },
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Taken")
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            border = BorderStroke(1.5.dp, if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = "Mark $name as taken" },
        ) { Text("Take") }
    }
}
