package com.harrycodess.pills.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.data.parseQty
import com.harrycodess.pills.data.qtyPlain
import com.harrycodess.pills.domain.ALL_DAYS
import com.harrycodess.pills.domain.Frequency
import com.harrycodess.pills.domain.MealTiming
import com.harrycodess.pills.domain.MedForm
import com.harrycodess.pills.domain.MedKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime

data class EditForm(
    val name: String = "",
    val kind: MedKind = MedKind.SUPPLEMENT,
    val form: MedForm = MedForm.TABLET,
    val strength: String = "",
    val dose: Double = 1.0,
    val frequency: Frequency = Frequency.DAILY,
    val daysMask: Int = ALL_DAYS,
    val times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val meal: MealTiming = MealTiming.ANY,
    val stock: String = "",
    val refillReminder: Boolean = true,
    val lowThreshold: String = "7",
    val colorIndex: Int = 0,
    val notes: String = "",
)

data class EditState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val form: EditForm = EditForm(),
    val nameError: String? = null,
    val scheduleError: String? = null,
    val saving: Boolean = false,
)

sealed interface EditEvent {
    data object Saved : EditEvent
    data object Deleted : EditEvent
}

class EditMedicationViewModel(
    private val repo: PillsRepository,
    private val medicationId: Long?,
) : ViewModel() {
    private val _state = MutableStateFlow(EditState())
    val state: StateFlow<EditState> = _state.asStateFlow()

    private val _events = MutableStateFlow<EditEvent?>(null)
    val events: StateFlow<EditEvent?> = _events.asStateFlow()

    private var original: Medication? = null
    /** The stock text as first shown, to tell whether the user edited it. */
    private var originalStockText: String? = null

    init {
        viewModelScope.launch {
            val med = medicationId?.let { repo.getMedication(it) }
            original = med
            val form = if (med != null) {
                EditForm(
                    name = med.name,
                    kind = med.kind,
                    form = med.form,
                    strength = med.strength,
                    dose = med.dose,
                    frequency = med.frequency,
                    daysMask = med.daysMask,
                    times = med.times,
                    meal = med.meal,
                    stock = med.stock.qtyPlain(),
                    refillReminder = med.refillReminder,
                    lowThreshold = med.lowThreshold.toString(),
                    colorIndex = med.colorIndex,
                    notes = med.notes,
                )
            } else {
                val settings = repo.settingsStore.current()
                val count = repo.allMedications().size
                EditForm(lowThreshold = settings.defaultLowThreshold.toString(), colorIndex = count)
            }
            originalStockText = form.stock
            _state.value = EditState(loading = false, isNew = med == null, form = form)
        }
    }

    fun edit(transform: (EditForm) -> EditForm) {
        _state.update { it.copy(form = transform(it.form), nameError = null, scheduleError = null) }
    }

    fun toggleDay(bit: Int) = edit { it.copy(daysMask = it.daysMask xor bit) }

    fun setTime(index: Int?, time: LocalTime) = edit { f ->
        val times = if (index == null) f.times + time else f.times.toMutableList().also { it[index] = time }
        f.copy(times = times.distinct().sorted())
    }

    fun removeTime(index: Int) = edit { f -> f.copy(times = f.times.filterIndexed { i, _ -> i != index }) }

    fun save() {
        val s = _state.value
        val f = s.form
        if (f.name.isBlank()) {
            _state.update { it.copy(nameError = "Give it a name") }
            return
        }
        if (f.frequency != Frequency.AS_NEEDED && f.times.isEmpty()) {
            _state.update { it.copy(scheduleError = "Add at least one reminder time") }
            return
        }
        if (f.frequency == Frequency.SPECIFIC_DAYS && f.daysMask and ALL_DAYS == 0) {
            _state.update { it.copy(scheduleError = "Pick at least one day") }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            // Start from the latest saved row: a dose may have been taken from a notification
            // while this screen was open, and its stock change must not be overwritten.
            val latest = original?.let { repo.getMedication(it.id) }
            val base = latest ?: original ?: Medication(name = f.name)
            val stock = if (latest != null && f.stock == originalStockText) latest.stock else parseQty(f.stock) ?: 0.0
            repo.save(
                base.copy(
                    name = f.name.trim(),
                    kind = f.kind,
                    form = f.form,
                    strength = f.strength.trim(),
                    dose = f.dose,
                    frequency = f.frequency,
                    daysMask = if (f.frequency == Frequency.SPECIFIC_DAYS) f.daysMask else ALL_DAYS,
                    times = if (f.frequency == Frequency.AS_NEEDED) emptyList() else f.times,
                    meal = f.meal,
                    stock = stock,
                    refillReminder = f.refillReminder,
                    lowThreshold = f.lowThreshold.toIntOrNull() ?: 0,
                    colorIndex = f.colorIndex,
                    notes = f.notes.trim(),
                )
            )
            _events.value = EditEvent.Saved
        }
    }

    fun delete() {
        val med = original ?: return
        viewModelScope.launch {
            repo.delete(med)
            _events.value = EditEvent.Deleted
        }
    }

    fun consumeEvent() {
        _events.value = null
    }
}
