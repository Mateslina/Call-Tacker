package cz.cvut.fit.calltracker.features.timetracking.export.ui

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_HELP_TEXT
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME

data class TimesmithCallExportUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val requiresLogin: Boolean = false,
    val saveCompleted: Boolean = false,
    val callLogId: String = "",
    val number: String = "",
    val displayName: String = "",
    val description: String = "",
    val billable: Boolean = true,
    val startTimeIso: String = "",
    val endTimeIso: String = "",
    val startLabel: String = "",
    val endLabel: String = "",
    val durationLabel: String = "",
    val isGroupExport: Boolean = false,
    val totalCallsCount: Int = 1,
    val pendingCallsCount: Int = 1,
    val alreadyExportedCallsCount: Int = 0,
    val selectedProjectId: String? = null,
    val selectedTagIds: Set<String> = emptySet(),
    val availableProjects: List<TimesmithProject> = emptyList(),
    val availableTags: List<TimesmithTag> = emptyList(),
    val requiredTagId: String? = null,
    val requiredTagName: String = CALL_TRACKER_SYNC_TAG_NAME,
    val requiredTagHelpText: String = CALL_TRACKER_SYNC_TAG_HELP_TEXT,
    val errorMessage: String? = null,
    val savedMessage: String? = null
) {
    val selectedProject: TimesmithProject?
        get() = availableProjects.firstOrNull { it.id == selectedProjectId }

    val selectedTags: List<TimesmithTag>
        get() = availableTags.filter { it.id in selectedTagIds }
}