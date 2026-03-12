package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

data class RecentsUiState(
    val isLoading: Boolean = false,
    val items: List<CallLogEntry> = emptyList(),
    val selectedFilter: RecentsFilter = RecentsFilter.ALL,
    val message: String? = null
) {
    val filteredItems: List<CallLogEntry>
        get() = items.filter { selectedFilter.matches(it.type) }
}