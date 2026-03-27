package cz.cvut.fit.calltracker.features.timetracking.settings.ui

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag

data class TimeTrackingSettingsUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val projects: List<TimesmithProject> = emptyList(),
    val tags: List<TimesmithTag> = emptyList(),
    val selectedProjectId: String? = null,
    val selectedTagIds: Set<String> = emptySet(),
    val billable: Boolean = true,
    val automaticCallSyncEnabled: Boolean = true,
    val pendingExportsCount: Int = 0,
    val errorMessage: String? = null,
    val savedMessage: String? = null
) {
    val selectedProjectName: String?
        get() = projects.firstOrNull { it.id == selectedProjectId }?.name
}