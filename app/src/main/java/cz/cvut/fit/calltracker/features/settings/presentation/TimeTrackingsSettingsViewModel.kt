package cz.cvut.fit.calltracker.features.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithCacheManager
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.settings.domain.AppThemeMode
import cz.cvut.fit.calltracker.features.settings.domain.TimeEntryTitleMode
import cz.cvut.fit.calltracker.features.settings.domain.TimeTrackingSettings
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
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
    private val appAccessManager: AppAccessManager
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
        _uiState.update {
            it.copy(accessState = appAccessManager.getState())
        }
    }

    fun load() {
        viewModelScope.launch {
            val savedProjectId = settings.getDefaultProject()
            val savedTagIds = settings.getDefaultTags().toSet()
            val savedBillable = settings.isDefaultBillable()
            val automaticCallSyncEnabled = settings.isAutomaticCallSyncEnabled()
            val appThemeMode = settings.getAppThemeMode()
            val timeEntryTitleMode = settings.getTimeEntryTitleMode()

            val cachedProjects = timesmithRepository.getCachedProjects()
            val cachedTags = timesmithRepository.getCachedTags()
            val isLoggedIn = timesmithRepository.isLoggedIn()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedInToTimesmith = isLoggedIn,
                    projects = cachedProjects,
                    tags = cachedTags,
                    selectedProjectId = savedProjectId,
                    selectedTagIds = savedTagIds,
                    billable = savedBillable,
                    automaticCallSyncEnabled = automaticCallSyncEnabled,
                    appThemeMode = appThemeMode,
                    timeEntryTitleMode = timeEntryTitleMode,
                    accessState = appAccessManager.getState(),
                    errorMessage = null
                )
            }

            if (!isLoggedIn) {
                _uiState.update {
                    it.copy(
                        timesmithUserName = null,
                        timesmithUserEmail = null
                    )
                }
                return@launch
            }

            runCatching {
                val user = runCatching { timesmithRepository.getCurrentUser() }.getOrNull()

                runCatching { timesmithRepository.refreshProjects(force = false) }
                runCatching { timesmithRepository.refreshTags(force = false) }

                val refreshedProjects = timesmithRepository.getCachedProjects()
                val refreshedTags = timesmithRepository.getCachedTags()

                Triple(user?.name, user?.email, refreshedProjects to refreshedTags)
            }.onSuccess { (name, email, pair) ->
                val (projects, tags) = pair

                _uiState.update {
                    it.copy(
                        isLoggedInToTimesmith = true,
                        timesmithUserName = name,
                        timesmithUserEmail = email,
                        projects = projects,
                        tags = tags
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        errorMessage = throwable.message ?: "Failed to load Timesmith account data."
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

    fun onAutomaticCallSyncChanged(enabled: Boolean) {
        settings.setAutomaticCallSyncEnabled(enabled)
        _uiState.update { it.copy(automaticCallSyncEnabled = enabled) }
    }

    fun onAppThemeModeChanged(mode: AppThemeMode) {
        settings.setAppThemeMode(mode)
        _uiState.update { it.copy(appThemeMode = mode) }
    }

    fun onTimeEntryTitleModeChanged(mode: TimeEntryTitleMode) {
        settings.setTimeEntryTitleMode(mode)
        _uiState.update { it.copy(timeEntryTitleMode = mode) }
    }

    fun onLogoutClick() {
        viewModelScope.launch {
            runCatching {
                timesmithRepository.logout()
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
}