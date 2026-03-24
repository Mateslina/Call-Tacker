package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry

data class TimeEntriesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val entries: List<TimesmithTimeEntry> = emptyList(),
    val total: Int = 0,
    val canLoadMore: Boolean = false,
    val errorMessage: String? = null
)