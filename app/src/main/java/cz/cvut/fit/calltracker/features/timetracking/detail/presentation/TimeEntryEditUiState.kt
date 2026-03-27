package cz.cvut.fit.calltracker.features.timetracking.detail.presentation

import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_HELP_TEXT
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME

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
    val requiredTagId: String? = null,
    val requiredTagName: String = CALL_TRACKER_SYNC_TAG_NAME,
    val requiredTagHelpText: String = CALL_TRACKER_SYNC_TAG_HELP_TEXT,
    val errorMessage: String? = null,
    val savedMessage: String? = null
)