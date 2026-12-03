package com.harrycodess.pills.ui.edit

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harrycodess.pills.ads.Interstitials
import com.harrycodess.pills.data.display
import com.harrycodess.pills.data.cleanQtyInput
import com.harrycodess.pills.data.qty
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.MealTiming
import com.harrycodess.pills.domain.MedForm
import com.harrycodess.pills.domain.MedKind
import com.harrycodess.pills.domain.bit
import com.harrycodess.pills.ui.appViewModel
import com.harrycodess.pills.ui.theme.PillColors
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMedicationScreen(
    medicationId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val vm = appViewModel { EditMedicationViewModel(it.repository, medicationId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val event by vm.events.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // The interstitial can only be shown after saving here, so this is the one place it loads.
    LaunchedEffect(Unit) { Interstitials.preload(context) }

    LaunchedEffect(event) {
        when (event) {
            EditEvent.Saved -> { vm.consumeEvent(); onSaved() }
            EditEvent.Deleted -> { vm.consumeEvent(); onDeleted() }
            null -> Unit
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(if (state.isNew) "Add medication" else "Edit medication", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Button(
                        onClick = vm::save,
                        enabled = !state.loading && !state.saving,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(56.dp),
                    ) {
                        Text(if (state.isNew) "Save medication" else "Save changes", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) { padding ->
        if (state.loading) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            FormFields(state, vm)
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${state.form.name}?") },
            text = { Text("Its reminders and dose history will be removed.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.delete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FormFields(state: EditState, vm: EditMedicationViewModel) {
    val f = state.form
    // null = closed, -1 = adding a new time, otherwise the index being edited.
    var pickerFor by remember { mutableStateOf<Int?>(null) }

    OutlinedTextField(
        value = f.name,
        onValueChange = { v -> vm.edit { it.copy(name = v) } },
        label = { Text("Name") },
        placeholder = { Text("e.g. Vitamin D3") },
        isError = state.nameError != null,
        supportingText = if (state.nameError != null) {
            { Text(state.nameError) }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )

    Section("Type") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            MedKind.entries.forEachIndexed { i, kind ->
                SegmentedButton(
                    selected = f.kind == kind,
                    onClick = { vm.edit { it.copy(kind = kind) } },
                    shape = SegmentedButtonDefaults.itemShape(i, MedKind.entries.size),
                ) { Text(kind.label) }
            }
        }
    }

    Section("Form") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MedForm.entries.forEach { form ->
                ChoiceTile(
                    label = form.label,
                    selected = f.form == form,
                    onClick = { vm.edit { it.copy(form = form) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        OutlinedTextField(
            value = f.strength,
            onValueChange = { v -> vm.edit { it.copy(strength = v) } },
            label = { Text("Strength") },
            placeholder = { Text("500 mg") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Dose per intake", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Stepper(
                value = f.dose,
                label = "${f.dose.qty()} ${f.form.unit(f.dose)}",
                onChange = { d -> vm.edit { it.copy(dose = d.coerceIn(DOSE_STEP, MAX_DOSE)) } },
            )
        }
    }

    Section("Colour") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillColors.forEachIndexed { i, color ->
                val selected = f.colorIndex % PillColors.size == i
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(
                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier
                        )
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { vm.edit { it.copy(colorIndex = i) } })
                        .semantics { contentDescription = "Colour ${i + 1}" },
                ) {
                    if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    Section("How often") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val options = listOf(Frequency.DAILY to "Every day", Frequency.SPECIFIC_DAYS to "Some days", Frequency.AS_NEEDED to "As needed")
            options.forEachIndexed { i, (freq, label) ->
                SegmentedButton(
                    selected = f.frequency == freq,
                    onClick = {
                        vm.edit {
                            val times = if (freq != Frequency.AS_NEEDED && it.times.isEmpty()) listOf(LocalTime.of(8, 0)) else it.times
                            it.copy(frequency = freq, times = times)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label, maxLines = 1) }
            }
        }
        if (f.frequency == Frequency.SPECIFIC_DAYS) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                DayOfWeek.values().forEach { day ->
                    val on = f.daysMask and day.bit() != 0
                    FilterChip(
                        selected = on,
                        onClick = { vm.toggleDay(day.bit()) },
                        label = {
                            Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()))
                        },
                        modifier = Modifier.weight(1f).semantics {
                            contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
                        },
                    )
                }
            }
        }
        if (f.frequency == Frequency.AS_NEEDED) {
            Text(
                "No reminders. Log it from the Today screen when you take it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (f.frequency != Frequency.AS_NEEDED) {
        Section("Reminder times") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                f.times.forEachIndexed { i, time ->
                    InputChip(
                        selected = true,
                        onClick = { pickerFor = i },
                        label = { Text(time.display()) },
                        leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove ${time.display()}",
                                modifier = Modifier.size(18.dp).clip(CircleShape).clickable { vm.removeTime(i) },
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
                            selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.inverseOnSurface,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.inverseOnSurface,
                        ),
                        modifier = Modifier.heightIn(min = 44.dp),
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { pickerFor = -1 },
                    label = { Text("Add time") },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 44.dp),
                )
            }
            state.scheduleError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    Section("Food") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MealTiming.entries.forEach { meal ->
                FilterChip(
                    selected = f.meal == meal,
                    onClick = { vm.edit { it.copy(meal = meal) } },
                    label = { Text(meal.label) },
                    modifier = Modifier.heightIn(min = 44.dp),
                )
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(
                value = f.stock,
                onValueChange = { v -> vm.edit { it.copy(stock = cleanQtyInput(v)) } },
                label = { Text("Currently on hand") },
                suffix = { Text(f.form.unitPlural) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Low-stock reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Notify me when I'm running out",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = f.refillReminder, onCheckedChange = { on -> vm.edit { it.copy(refillReminder = on) } })
            }
            if (f.refillReminder) {
                OutlinedTextField(
                    value = f.lowThreshold,
                    onValueChange = { v -> vm.edit { it.copy(lowThreshold = cleanQtyInput(v).filter(Char::isDigit).take(4)) } },
                    label = { Text("Remind me when this many are left") },
                    suffix = { Text(f.form.unitPlural) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    OutlinedTextField(
        value = f.notes,
        onValueChange = { v -> vm.edit { it.copy(notes = v) } },
        label = { Text("Notes (optional)") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )

    pickerFor?.let { index ->
        val initial = if (index >= 0) f.times.getOrNull(index) ?: LocalTime.of(8, 0) else LocalTime.of(20, 0)
        TimePickerDialog(
            initial = initial,
            onDismiss = { pickerFor = null },
            onConfirm = { time ->
                vm.setTime(if (index >= 0) index else null, time)
                pickerFor = null
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ChoiceTile(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier.height(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Doses go up and down in halves: 0.5 tablet, 1.5 capsules, 2.5 ml. */
private const val DOSE_STEP = 0.5
private const val MAX_DOSE = 50.0

@Composable
private fun Stepper(value: Double, label: String, onChange: (Double) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            FilledTonalIconButton(
                onClick = { onChange(value - DOSE_STEP) },
                enabled = value > DOSE_STEP,
                modifier = Modifier.semantics { contentDescription = "Decrease dose" },
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = { onChange(value + DOSE_STEP) },
                enabled = value < MAX_DOSE,
                modifier = Modifier.semantics { contentDescription = "Increase dose" },
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminder time") },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
