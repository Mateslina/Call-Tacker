package cz.cvut.fit.calltracker.features.timetracking.settings.presentation

import TimeTrackingSettingsUiState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
import cz.cvut.fit.calltracker.features.timetracking.settings.TimeTrackingSettings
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
    private val callExportRepository: CallExportRepository,
    private val settings: TimeTrackingSettings,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeTrackingSettingsUiState())
    val uiState: StateFlow<TimeTrackingSettingsUiState> = _uiState.asStateFlow()

    init {
        observeNetworkStatus()
        observePendingExports()
        load()
    }

    private fun observePendingExports() {
        viewModelScope.launch {
            callExportRepository.observePendingCount().collect { count ->
                _uiState.update {
                    it.copy(pendingExportsCount = count)
                }
            }
        }
    }

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            networkMonitor.observeIsOnline().collect { isOnline ->
                _uiState.update {
                    it.copy(isOffline = !isOnline)
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            val hasAnyCachedData = _uiState.value.projects.isNotEmpty() || _uiState.value.tags.isNotEmpty()

            _uiState.update {
                it.copy(
                    isLoading = !hasAnyCachedData,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            val cachedProjects = timesmithRepository.getCachedProjects()
            val cachedTags = timesmithRepository.getCachedTags()

            val savedProjectId = settings.getDefaultProject()
            val savedTagIds = settings.getDefaultTags().toSet()
            val savedBillable = settings.isDefaultBillable()
            val automaticCallSyncEnabled = settings.isAutomaticCallSyncEnabled()

            val selectedProjectId = savedProjectId
                ?.takeIf { selectedId -> cachedProjects.any { it.id == selectedId } }

            val selectedTagIds = savedTagIds
                .filter { selectedId -> cachedTags.any { it.id == selectedId } }
                .toSet()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    projects = cachedProjects,
                    tags = cachedTags,
                    selectedProjectId = selectedProjectId,
                    selectedTagIds = selectedTagIds,
                    billable = savedBillable,
                    automaticCallSyncEnabled = automaticCallSyncEnabled
                )
            }

            runCatching {
                timesmithRepository.refreshProjects(force = false)
                timesmithRepository.refreshTags(force = false)

                val refreshedProjects = timesmithRepository.getCachedProjects()
                val refreshedTags = timesmithRepository.getCachedTags()

                refreshedProjects to refreshedTags
            }.onSuccess { (projects, tags) ->
                val refreshedSelectedProjectId = savedProjectId
                    ?.takeIf { selectedId -> projects.any { it.id == selectedId } }

                val refreshedSelectedTagIds = savedTagIds
                    .filter { selectedId -> tags.any { it.id == selectedId } }
                    .toSet()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        projects = projects,
                        tags = tags,
                        selectedProjectId = refreshedSelectedProjectId,
                        selectedTagIds = refreshedSelectedTagIds
                    )
                }
            }.onFailure { throwable ->
                if (cachedProjects.isEmpty() && cachedTags.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.message ?: "Nepodařilo se načíst Timesmith settings."
                        )
                    }
                }
            }
        }
    }

    fun onProjectSelected(projectId: String?) {
        _uiState.update {
            it.copy(
                selectedProjectId = projectId,
                savedMessage = null
            )
        }
    }

    fun onTagToggled(tagId: String) {
        _uiState.update { state ->
            val updated = state.selectedTagIds.toMutableSet()
            if (updated.contains(tagId)) {
                updated.remove(tagId)
            } else {
                updated.add(tagId)
            }

            state.copy(
                selectedTagIds = updated,
                savedMessage = null
            )
        }
    }

    fun onBillableChanged(billable: Boolean) {
        _uiState.update {
            it.copy(
                billable = billable,
                savedMessage = null
            )
        }
    }

    fun onAutomaticCallSyncChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(
                automaticCallSyncEnabled = enabled,
                savedMessage = null
            )
        }
    }

    fun onSaveClick() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                settings.setDefaultProject(_uiState.value.selectedProjectId)
                settings.setDefaultTags(_uiState.value.selectedTagIds.toList())
                settings.setDefaultBillable(_uiState.value.billable)
                settings.setAutomaticCallSyncEnabled(_uiState.value.automaticCallSyncEnabled)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Nastavení bylo uloženo."
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Nepodařilo se uložit Timesmith settings."
                    )
                }
            }
        }
    }

    fun onErrorMessageShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onSavedMessageShown() {
        _uiState.update { it.copy(savedMessage = null) }
    }

    private data class SettingsLoadResult(
        val projects: List<TimesmithProject>,
        val tags: List<TimesmithTag>,
        val selectedProjectId: String?,
        val selectedTagIds: Set<String>,
        val billable: Boolean,
        val automaticCallSyncEnabled: Boolean
    )
}