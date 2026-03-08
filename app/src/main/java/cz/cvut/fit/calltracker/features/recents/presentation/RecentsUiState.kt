package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

data class RecentsUiState(
    val isLoading: Boolean = false,
    val items: List<CallLogEntry> = emptyList(),
    val message: String? = null
)