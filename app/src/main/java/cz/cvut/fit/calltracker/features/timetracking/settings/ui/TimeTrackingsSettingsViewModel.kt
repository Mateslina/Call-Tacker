package cz.cvut.fit.calltracker.features.timetracking.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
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
    private val settings: TimeTrackingSettings
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeTrackingSettingsUiState())
    val uiState: StateFlow<TimeTrackingSettingsUiState> = _uiState.asStateFlow()

    init {
        load()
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
                val projects = timesmithRepository.getProjects()
                val tags = timesmithRepository.getTags()

                val savedProjectId = settings.getDefaultProject()
                val savedTagIds = settings.getDefaultTags().toSet()
                val savedBillable = settings.isDefaultBillable()

                Triple(projects, tags, Triple(savedProjectId, savedTagIds, savedBillable))
            }.onSuccess { result ->
                val projects = result.first
                val tags = result.second
                val saved = result.third

                val selectedProjectId = saved.first
                    ?.takeIf { selectedId -> projects.any { it.id == selectedId } }

                val selectedTagIds = saved.second.filter { selectedId ->
                    tags.any { it.id == selectedId }
                }.toSet()

                _uiState.value = TimeTrackingSettingsUiState(
                    isLoading = false,
                    projects = projects,
                    tags = tags,
                    selectedProjectId = selectedProjectId,
                    selectedTagIds = selectedTagIds,
                    billable = saved.third
                )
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
                val state = _uiState.value
                settings.setDefaultProject(state.selectedProjectId)
                settings.setDefaultTags(state.selectedTagIds.toList())
                settings.setDefaultBillable(state.billable)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Nastavení uloženo."
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Uložení selhalo."
                    )
                }
            }
        }
    }

    fun onSavedMessageShown() {
        _uiState.update {
            it.copy(savedMessage = null)
        }
    }

    fun onErrorMessageShown() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }
}