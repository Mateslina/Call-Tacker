package cz.cvut.fit.calltracker.features.timetracking.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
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
    private val settings: TimeTrackingSettings
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeTrackingSettingsUiState())
    val uiState: StateFlow<TimeTrackingSettingsUiState> = _uiState.asStateFlow()

    init {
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

    fun load() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                timesmithRepository.refreshProjects(force = false)
                timesmithRepository.refreshTags(force = false)

                val projects = timesmithRepository.getCachedProjects()
                val tags = timesmithRepository.getCachedTags()

                val savedProjectId = settings.getDefaultProject()
                val savedTagIds = settings.getDefaultTags().toSet()
                val savedBillable = settings.isDefaultBillable()
                val automaticCallSyncEnabled = settings.isAutomaticCallSyncEnabled()

                SettingsLoadResult(
                    projects = projects,
                    tags = tags,
                    selectedProjectId = savedProjectId,
                    selectedTagIds = savedTagIds,
                    billable = savedBillable,
                    automaticCallSyncEnabled = automaticCallSyncEnabled
                )
            }.onSuccess { result ->
                val selectedProjectId = result.selectedProjectId
                    ?.takeIf { selectedId -> result.projects.any { it.id == selectedId } }

                val selectedTagIds = result.selectedTagIds
                    .filter { selectedId -> result.tags.any { it.id == selectedId } }
                    .toSet()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        projects = result.projects,
                        tags = result.tags,
                        selectedProjectId = selectedProjectId,
                        selectedTagIds = selectedTagIds,
                        billable = result.billable,
                        automaticCallSyncEnabled = result.automaticCallSyncEnabled
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Nepodařilo se načíst Timesmith settings."
                    )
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
        val projects: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject>,
        val tags: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag>,
        val selectedProjectId: String?,
        val selectedTagIds: Set<String>,
        val billable: Boolean,
        val automaticCallSyncEnabled: Boolean
    )
}