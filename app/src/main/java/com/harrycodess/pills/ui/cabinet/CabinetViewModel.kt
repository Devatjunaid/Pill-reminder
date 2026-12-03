package com.harrycodess.pills.ui.cabinet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harrycodess.pills.data.Medication
import com.harrycodess.pills.data.isLow
import com.harrycodess.pills.data.PillsRepository
import com.harrycodess.pills.domain.MedKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CabinetFilter(val label: String) {
    ALL("All"),
    SUPPLEMENTS("Supplements"),
    MEDICATIONS("Medications"),
    LOW("Low stock"),
}

data class CabinetState(
    val loading: Boolean = true,
    val all: List<Medication> = emptyList(),
    val shown: List<Medication> = emptyList(),
    val query: String = "",
    val filter: CabinetFilter = CabinetFilter.ALL,
) {
    val lowCount: Int get() = all.count { it.isLow }
}

class CabinetViewModel(private val repo: PillsRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(CabinetFilter.ALL)

    val state: StateFlow<CabinetState> = combine(repo.medications, query, filter) { meds, q, f ->
        val shown = meds.filter { med ->
            val matchesFilter = when (f) {
                CabinetFilter.ALL -> true
                CabinetFilter.SUPPLEMENTS -> med.kind == MedKind.SUPPLEMENT
                CabinetFilter.MEDICATIONS -> med.kind == MedKind.MEDICATION
                CabinetFilter.LOW -> med.isLow
            }
            matchesFilter && (q.isBlank() || med.name.contains(q.trim(), ignoreCase = true))
        }.sortedWith(compareByDescending<Medication> { it.isLow }.thenBy { it.name.lowercase() })
        CabinetState(false, meds, shown, q, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CabinetState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFilter(value: CabinetFilter) {
        filter.value = value
    }

    fun refill(med: Medication, amount: Double) = viewModelScope.launch { repo.refill(med.id, amount) }
}
