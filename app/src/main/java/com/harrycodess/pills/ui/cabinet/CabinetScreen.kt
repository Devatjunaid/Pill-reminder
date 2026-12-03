package com.harrycodess.pills.ui.cabinet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harrycodess.pills.data.cleanQtyInput
import com.harrycodess.pills.data.parseQty
import com.harrycodess.pills.data.stockAmountText
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.isLow
import com.harrycodess.pills.data.doseText
import com.harrycodess.pills.data.scheduleText
import com.harrycodess.pills.data.stockText
import com.harrycodess.pills.data.supplyText
import com.harrycodess.pills.ui.EmptyState
import com.harrycodess.pills.ui.NoticeCard
import com.harrycodess.pills.ui.PillBadge
import com.harrycodess.pills.ui.appViewModel

@Composable
fun CabinetScreen(onAdd: () -> Unit, onEdit: (Long) -> Unit) {
    val vm = appViewModel { CabinetViewModel(it.repository) }
    val state by vm.state.collectAsStateWithLifecycle()
    var refilling by remember { mutableStateOf<Medication?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Cabinet", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${state.all.size} items · ${state.lowCount} need a refill",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledIconButton(
                    onClick = onAdd,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Filled.Add, contentDescription = "Add medication") }
            }
        }
        if (!state.loading && state.all.isEmpty()) {
            item {
                EmptyState(
                    title = "Your cabinet is empty",
                    body = "Add what you take and the app counts down your stock with every dose.",
                ) {
                    TextButton(onClick = onAdd) { Text("Add medication") }
                }
            }
            return@LazyColumn
        }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Search pills & supplements") },
                label = null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CabinetFilter.entries) { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { vm.setFilter(f) },
                        label = { Text(f.label) },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
                            selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        modifier = Modifier.height(40.dp),
                    )
                }
            }
        }
        if (state.lowCount > 0 && state.filter != CabinetFilter.LOW) {
            item {
                val n = state.lowCount
                NoticeCard(
                    icon = Icons.Outlined.WarningAmber,
                    text = if (n == 1) "1 item is running low. Refill soon to stay on track."
                    else "$n items are running low. Refill soon to stay on track.",
                    warning = true,
                    actionLabel = "Show",
                    onAction = { vm.setFilter(CabinetFilter.LOW) },
                )
            }
        }
        if (state.shown.isEmpty()) {
            item {
                Text(
                    "Nothing matches.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        items(state.shown, key = { it.id }) { med ->
            CabinetCard(med, onOpen = { onEdit(med.id) }, onRefill = { refilling = med })
        }
    }

    refilling?.let { med ->
        RefillDialog(
            med = med,
            onDismiss = { refilling = null },
            onConfirm = { amount ->
                vm.refill(med, amount)
                refilling = null
            },
        )
    }
}

@Composable
private fun CabinetCard(med: Medication, onOpen: () -> Unit, onRefill: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PillBadge(med.colorIndex)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(med.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val detail = listOf(med.strength, med.doseText(), med.scheduleText()).filter { it.isNotBlank() }
                    Text(
                        detail.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                if (med.isLow) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(13.dp),
                    ) {
                        Text("Low", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
            val progress = if (med.packSize <= 0.0) 0f else (med.stock / med.packSize).toFloat().coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { maxOf(progress, if (med.stock > 0) 0.04f else 0f) },
                color = if (med.isLow) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(med.stockText(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(med.supplyText(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(onClick = onRefill, label = { Text("Refill") }, modifier = Modifier.heightIn(min = 44.dp))
            }
        }
    }
}

@Composable
private fun RefillDialog(med: Medication, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf("") }
    val amount = parseQty(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refill ${med.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "You have ${med.stockAmountText()}. How many are you adding?",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90).forEach { preset ->
                        FilterChip(
                            selected = amount == preset.toDouble(),
                            onClick = { text = preset.toString() },
                            label = { Text("+$preset") },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = cleanQtyInput(v) },
                    label = { Text("Amount") },
                    suffix = { Text(med.form.unitPlural) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { amount?.let(onConfirm) }, enabled = amount != null && amount > 0) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
