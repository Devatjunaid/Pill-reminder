package com.harrycodess.pills.ui.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import com.harrycodess.pills.R
import com.harrycodess.pills.data.stockAmountText
import com.harrycodess.pills.data.supplyText
import com.harrycodess.pills.domain.DayAdherence
import com.harrycodess.pills.ui.EmptyState
import com.harrycodess.pills.ui.PillBadge
import com.harrycodess.pills.ui.appViewModel
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen() {
    val vm = appViewModel { InsightsViewModel(it.repository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun shareReport() {
        val appName = context.getString(R.string.app_name)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "$appName: adherence report")
            .putExtra(Intent.EXTRA_TEXT, vm.reportText(appName))
        context.startActivity(Intent.createChooser(send, "Share report"))
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Insights", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                if (!state.loading && state.hasSchedule) {
                    FilledTonalButton(onClick = { shareReport() }) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share report")
                    }
                }
            }
        }
        if (!state.loading && !state.hasSchedule) {
            item {
                EmptyState(
                    title = "No history yet",
                    body = "Once you have scheduled doses, your weekly progress and streaks show up here.",
                )
            }
            return@LazyColumn
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${state.weekPercent}%", "Last 7 days", Modifier.weight(1f))
                StatTile("${state.monthPercent}%", "Last 30 days", Modifier.weight(1f))
                StatTile(if (state.streak == 1) "1 day" else "${state.streak} days", "Streak", Modifier.weight(1f))
            }
        }
        item { WeekChart(state.week) }
        if (state.perMed.isNotEmpty()) {
            item { Text("This week by item", style = MaterialTheme.typography.titleMedium) }
            items(state.perMed, key = { it.med.id }) { row ->
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PillBadge(row.med.colorIndex, size = 40.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text(row.med.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("${row.taken}/${row.scheduled}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { row.taken.toFloat() / row.scheduled },
                                strokeCap = StrokeCap.Round,
                                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                                gapSize = 0.dp,
                                drawStopIndicator = {},
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                            )
                        }
                    }
                }
            }
        }
        if (state.lowStock.isNotEmpty()) {
            item { Text("Running low", style = MaterialTheme.typography.titleMedium) }
            items(state.lowStock, key = { "low-${it.id}" }) { med ->
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PillBadge(med.colorIndex, size = 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text(med.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${med.stockAmountText()} left · ${med.supplyText()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeekChart(week: List<DayAdherence>) {
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Doses taken, last 7 days", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth().height(140.dp),
            ) {
                week.forEach { day ->
                    val label = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxHeight().semantics {
                            contentDescription = "$label: ${day.taken} of ${day.scheduled} taken"
                        },
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier.weight(1f).width(22.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(6.dp)),
                        ) {
                            if (day.scheduled > 0 && day.taken > 0) {
                                Box(
                                    Modifier.fillMaxWidth()
                                        .fillMaxHeight(day.ratio.coerceIn(0.04f, 1f))
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                                )
                            }
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
