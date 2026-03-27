package cz.cvut.fit.calltracker.features.timetracking.list.presentation

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry

data class TimeEntriesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isOffline: Boolean = false,
    val entries: List<TimesmithTimeEntry> = emptyList(),
    val projects: List<TimesmithProject> = emptyList(),
    val tags: List<TimesmithTag> = emptyList(),
    val total: Int = 0,
    val canLoadMore: Boolean = false,
    val searchQuery: String = "",
    val errorTitle: String? = null,
    val errorDescription: String? = null,
    val errorMessage: String? = null
)