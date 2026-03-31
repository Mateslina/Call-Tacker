package cz.cvut.fit.calltracker.features.settings.presentation

import cz.cvut.fit.calltracker.core.access.AppAccessState
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.settings.domain.AppThemeMode
import cz.cvut.fit.calltracker.features.settings.domain.TimeEntryTitleMode

data class TimeTrackingSettingsUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val isRefreshingMetadata: Boolean = false,

    val isLoggedInToTimesmith: Boolean = false,
    val timesmithUserName: String? = null,
    val timesmithUserEmail: String? = null,

    val projects: List<TimesmithProject> = emptyList(),
    val tags: List<TimesmithTag> = emptyList(),

    val selectedProjectId: String? = null,
    val selectedTagIds: Set<String> = emptySet(),
    val billable: Boolean = true,

    val automaticCallSyncEnabled: Boolean = true,
    val automaticCallTrackingEnabled: Boolean = true,
    val pendingExportsCount: Int = 0,

    val isBatteryOptimizationIgnored: Boolean = false,
    val batteryOptimizationPromptCompleted: Boolean = false,
    val batteryOptimizationManuallySkipped: Boolean = false,

    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val timeEntryTitleMode: TimeEntryTitleMode = TimeEntryTitleMode.BOTH,

    val accessState: AppAccessState = AppAccessState(),

    val errorMessage: String? = null,
    val message: String? = null
) {
    val selectedProjectName: String?
        get() = projects.firstOrNull { it.id == selectedProjectId }?.name
}