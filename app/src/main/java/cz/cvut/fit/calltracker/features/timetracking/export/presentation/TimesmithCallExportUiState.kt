package cz.cvut.fit.calltracker.features.timetracking.export.presentation

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_HELP_TEXT
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME

data class TimesmithCallExportUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isOffline: Boolean = false,
    val isRefreshingMetadata: Boolean = false,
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
    val callItems: List<TimesmithExportCallItemUi> = emptyList(),
    val selectedCallLogIds: Set<String> = emptySet(),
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

    val selectedPendingCallsCount: Int
        get() = callItems.count { !it.isAlreadyExported && it.callLogId in selectedCallLogIds }

    val canSelectAllPending: Boolean
        get() = callItems.any { !it.isAlreadyExported && it.callLogId !in selectedCallLogIds }

    val canUnselectAllPending: Boolean
        get() = callItems.any { !it.isAlreadyExported && it.callLogId in selectedCallLogIds }
}

data class TimesmithExportCallItemUi(
    val callLogId: String,
    val number: String,
    val displayName: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val formattedDateTime: String,
    val formattedDuration: String,
    val isAlreadyExported: Boolean
)