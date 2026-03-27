package cz.cvut.fit.calltracker.features.timetracking.detail.presentation

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag

data class TimeEntryEditUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isOffline: Boolean = false,
    val entryId: String = "",
    val description: String = "",
    val billable: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val selectedProjectId: String? = null,
    val selectedTagIds: Set<String> = emptySet(),
    val projects: List<TimesmithProject> = emptyList(),
    val tags: List<TimesmithTag> = emptyList(),
    val errorMessage: String? = null,
    val savedMessage: String? = null
)