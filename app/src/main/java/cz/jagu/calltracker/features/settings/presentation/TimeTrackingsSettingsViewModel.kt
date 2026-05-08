package cz.jagu.calltracker.features.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.jagu.calltracker.core.access.AppAccessManager
import cz.jagu.calltracker.core.background.CallTrackingServiceController
import cz.jagu.calltracker.core.battery.BatteryOptimizationManager
import cz.jagu.calltracker.core.network.NetworkMonitor
import cz.jagu.calltracker.core.timesmith.domain.TimesmithCacheManager
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.features.settings.domain.AppThemeMode
import cz.jagu.calltracker.features.settings.domain.TimeEntryTitleMode
import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import cz.jagu.calltracker.features.timetracking.export.domain.CallExportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TimeTrackingSettingsViewModel @Inject constructor(
    private val timesmithRepository: TimesmithRepository,
    private val timesmithCacheManager: TimesmithCacheManager,
    private val callExportRepository: CallExportRepository,
    private val settings: TimeTrackingSettings,
    private val networkMonitor: NetworkMonitor,
    private val appAccessManager: AppAccessManager,
    private val callTrackingServiceController: CallTrackingServiceController,
    private val batteryOptimizationManager: BatteryOptimizationManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeTrackingSettingsUiState())
    val uiState: StateFlow<TimeTrackingSettingsUiState> = _uiState.asStateFlow()

    init {
        observeNetworkStatus()
        observePendingExports()
        refreshPermissionStatus()
        load()
    }

    private fun observePendingExports() {
        viewModelScope.launch {
            callExportRepository.observePendingCount().collect { count ->
                _uiState.update { it.copy(pendingExportsCount = count) }
            }
        }
    }

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            networkMonitor.observeIsOnline().collect { isOnline ->
                _uiState.update { it.copy(isOffline = !isOnline) }
            }
        }
    }

    fun refreshPermissionStatus() {
        val accessState = appAccessManager.getState()
        val normalizedTitleMode = normalizeTimeEntryTitleMode(
            current = _uiState.value.timeEntryTitleMode,
            hasReadContacts = accessState.hasReadContacts
        )

        if (normalizedTitleMode != _uiState.value.timeEntryTitleMode) {
            settings.setTimeEntryTitleMode(normalizedTitleMode)
        }

        _uiState.update {
            it.copy(
                accessState = accessState,
                timeEntryTitleMode = normalizedTitleMode
            )
        }
    }

    fun refreshBatteryOptimizationState() {
        _uiState.update {
            it.copy(
                isBatteryOptimizationIgnored = batteryOptimizationManager.isIgnoringBatteryOptimizations()
            )
        }
    }

    fun load() {
        viewModelScope.launch {
            val savedProjectId = settings.getDefaultProject()
            val savedTagIds = settings.getDefaultTags().toSet()
            val savedBillable = settings.isDefaultBillable()
            val automaticCallTrackingEnabled = settings.isAutomaticCallTrackingEnabled()
            val batteryOptimizationPromptCompleted = settings.isBatteryOptimizationPromptCompleted()
            val batteryOptimizationManuallySkipped = settings.isBatteryOptimizationManuallySkipped()
            val isBatteryOptimizationIgnored =
                batteryOptimizationManager.isIgnoringBatteryOptimizations()
            val appThemeMode = settings.getAppThemeMode()
            val accessState = appAccessManager.getState()
            val timeEntryTitleMode = normalizeTimeEntryTitleMode(
                current = settings.getTimeEntryTitleMode(),
                hasReadContacts = accessState.hasReadContacts
            )

            settings.setAutomaticCallSyncEnabled(automaticCallTrackingEnabled)
            settings.setTimeEntryTitleMode(timeEntryTitleMode)

            val isLoggedIn = timesmithRepository.isLoggedIn()

            if (isLoggedIn) {
                runCatching {
                    timesmithRepository.refreshIntegrations(force = false)
                }
            }

            val cachedProjects = timesmithRepository.getCachedProjects()
            val cachedTags = timesmithRepository.getCachedTags()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedInToTimesmith = isLoggedIn,
                    timesmithUserName = if (isLoggedIn) settings.getTimesmithUserName() else null,
                    timesmithUserEmail = if (isLoggedIn) settings.getTimesmithUserEmail() else null,
                    projects = cachedProjects,
                    tags = cachedTags,
                    selectedProjectId = savedProjectId,
                    selectedTagIds = savedTagIds,
                    billable = savedBillable,
                    automaticCallSyncEnabled = automaticCallTrackingEnabled,
                    automaticCallTrackingEnabled = automaticCallTrackingEnabled,
                    isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
                    batteryOptimizationPromptCompleted = batteryOptimizationPromptCompleted,
                    batteryOptimizationManuallySkipped = batteryOptimizationManuallySkipped,
                    appThemeMode = appThemeMode,
                    timeEntryTitleMode = timeEntryTitleMode,
                    accessState = accessState,
                    errorMessage = null
                )
            }

            if (!isLoggedIn) {
                settings.clearTimesmithAccount()
            }

            callTrackingServiceController.refreshTrackingState()
        }
    }

    fun refreshMetadata() {
        if (_uiState.value.isRefreshingMetadata) return
        if (!_uiState.value.isLoggedInToTimesmith) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshingMetadata = true,
                    errorMessage = null,
                    message = null
                )
            }

            runCatching {
                timesmithRepository.refreshProjects(force = true)
                timesmithRepository.refreshTags(force = true)
                timesmithRepository.refreshIntegrations(force = true)

                val refreshedProjects = timesmithRepository.getCachedProjects()
                val refreshedTags = timesmithRepository.getCachedTags()

                refreshedProjects to refreshedTags
            }.onSuccess { (refreshedProjects, refreshedTags) ->
                _uiState.update { current ->
                    val keptProjectId = current.selectedProjectId?.takeIf { selectedId ->
                        refreshedProjects.any { it.id == selectedId }
                    }

                    val keptTagIds = current.selectedTagIds.filterTo(mutableSetOf()) { selectedId ->
                        refreshedTags.any { it.id == selectedId }
                    }

                    current.copy(
                        isRefreshingMetadata = false,
                        projects = refreshedProjects,
                        tags = refreshedTags,
                        selectedProjectId = keptProjectId,
                        selectedTagIds = keptTagIds,
                        message = "Projects, tags and integrations refreshed"
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isRefreshingMetadata = false,
                        errorMessage = throwable.message
                            ?: "Failed to refresh projects, tags and integrations."
                    )
                }
            }
        }
    }

    fun onProjectSelected(projectId: String?) {
        settings.setDefaultProject(projectId)
        _uiState.update { it.copy(selectedProjectId = projectId) }
    }

    fun onTagToggled(tagId: String) {
        _uiState.update { state ->
            val updated = state.selectedTagIds.toMutableSet()
            if (updated.contains(tagId)) {
                updated.remove(tagId)
            } else {
                updated.add(tagId)
            }

            settings.setDefaultTags(updated.toList())
            state.copy(selectedTagIds = updated)
        }
    }

    fun onBillableChanged(billable: Boolean) {
        settings.setDefaultBillable(billable)
        _uiState.update { it.copy(billable = billable) }
    }

    fun onAutomaticCallTrackingChanged(enabled: Boolean) {
        settings.setAutomaticCallTrackingEnabled(enabled)
        settings.setAutomaticCallSyncEnabled(enabled)

        _uiState.update {
            it.copy(
                automaticCallTrackingEnabled = enabled,
                automaticCallSyncEnabled = enabled
            )
        }

        callTrackingServiceController.refreshTrackingState()
    }

    fun onBatteryOptimizationPromptCompleted() {
        settings.setBatteryOptimizationPromptCompleted(true)
        _uiState.update { it.copy(batteryOptimizationPromptCompleted = true) }
    }

    fun onBatteryOptimizationSkipped() {
        settings.setBatteryOptimizationPromptCompleted(true)
        settings.setBatteryOptimizationManuallySkipped(true)
        _uiState.update {
            it.copy(
                batteryOptimizationPromptCompleted = true,
                batteryOptimizationManuallySkipped = true
            )
        }
    }

    fun onReturnedFromBatteryOptimizationSettings() {
        settings.setBatteryOptimizationPromptCompleted(true)
        _uiState.update {
            it.copy(
                batteryOptimizationPromptCompleted = true,
                isBatteryOptimizationIgnored = batteryOptimizationManager.isIgnoringBatteryOptimizations()
            )
        }
    }

    fun onAppThemeModeChanged(mode: AppThemeMode) {
        settings.setAppThemeMode(mode)
        _uiState.update { it.copy(appThemeMode = mode) }
    }

    fun onTimeEntryTitleModeChanged(mode: TimeEntryTitleMode) {
        val normalizedMode = normalizeTimeEntryTitleMode(
            current = mode,
            hasReadContacts = _uiState.value.accessState.hasReadContacts
        )

        settings.setTimeEntryTitleMode(normalizedMode)
        _uiState.update { it.copy(timeEntryTitleMode = normalizedMode) }
    }

    fun onLogoutClick() {
        viewModelScope.launch {
            runCatching {
                timesmithRepository.logout()
                settings.clearTimesmithAccount()
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoggedInToTimesmith = false,
                        timesmithUserName = null,
                        timesmithUserEmail = null,
                        projects = emptyList(),
                        tags = emptyList(),
                        message = "Signed out from Timesmith."
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        errorMessage = throwable.message ?: "Failed to sign out."
                    )
                }
            }
        }
    }

    fun onClearCacheClick() {
        viewModelScope.launch {
            runCatching {
                timesmithCacheManager.clearLocalCache()
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        projects = emptyList(),
                        tags = emptyList(),
                        message = "Local Timesmith cache cleared."
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        errorMessage = throwable.message ?: "Failed to clear cache."
                    )
                }
            }
        }
    }

    fun onErrorMessageShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }

    private fun normalizeTimeEntryTitleMode(
        current: TimeEntryTitleMode,
        hasReadContacts: Boolean
    ): TimeEntryTitleMode {
        return if (hasReadContacts) {
            current
        } else {
            TimeEntryTitleMode.PHONE_NUMBER
        }
    }
}