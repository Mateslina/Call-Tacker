package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.navigation.Route
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.CallTimeEntryMappingUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TimeEntryEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timesmithRepository: TimesmithRepository,
    private val callTimeEntryMappingUpdater: CallTimeEntryMappingUpdater
) : ViewModel() {

    private val entryId: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_ENTRY_ID).orEmpty()

    private val _uiState = MutableStateFlow(
        TimeEntryEditUiState(
            isLoading = true,
            entryId = entryId
        )
    )
    val uiState: StateFlow<TimeEntryEditUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var hasHydratedForm = false

    init {
        observeCachedData()
        load()
    }

    fun load() {
        if (entryId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Chybí ID time entry."
                )
            }
            return
        }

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

                val cachedEntry = timesmithRepository.getCachedTrackedTimeEntry(entryId)
                if (cachedEntry == null) {
                    timesmithRepository.getTimeEntry(entryId)
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Nepodařilo se načíst detail time entry."
                    )
                }
            }
        }
    }

    fun onDescriptionChanged(value: String) {
        _uiState.update {
            it.copy(
                description = value,
                savedMessage = null
            )
        }
    }

    fun onBillableChanged(value: Boolean) {
        _uiState.update {
            it.copy(
                billable = value,
                savedMessage = null
            )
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

    fun onSaveClick(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.entryId.isBlank()) return
        if (state.endTime.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Time entry nemá endTime a nejde upravit jako dokončená položka.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                val updatedEntry = timesmithRepository.updateTimeEntry(
                    id = state.entryId,
                    request = UpdateTimesmithTimeEntryRequest(
                        description = state.description.trim(),
                        billable = state.billable,
                        startTime = state.startTime,
                        endTime = state.endTime,
                        projectId = state.selectedProjectId,
                        tagIds = state.selectedTagIds.toList()
                    )
                )

                callTimeEntryMappingUpdater.updateDefaultsFromEditedCallEntry(
                    entryId = updatedEntry.id,
                    projectId = updatedEntry.projectId,
                    tagIds = updatedEntry.safeTagIds,
                    billable = updatedEntry.billable
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Time entry byla uložena."
                    )
                }
                onSaved()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Nepodařilo se uložit time entry."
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

    private fun observeCachedData() {
        if (entryId.isBlank()) return

        observeJob?.cancel()
        observeJob = combine(
            timesmithRepository.observeTrackedTimeEntry(entryId),
            timesmithRepository.observeProjects(),
            timesmithRepository.observeTags()
        ) { entry, projects, tags ->
            Triple(entry, projects, tags)
        }.onEach { (entry, projects, tags) ->
            if (entry == null) {
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        projects = projects,
                        tags = tags
                    )
                }
                return@onEach
            }

            if (!hasHydratedForm) {
                hasHydratedForm = true
                _uiState.value = TimeEntryEditUiState(
                    isLoading = false,
                    entryId = entry.id,
                    description = entry.description.orEmpty(),
                    billable = entry.billable,
                    startTime = entry.startTime,
                    endTime = entry.endTime.orEmpty(),
                    selectedProjectId = entry.projectId?.takeIf { id ->
                        projects.any { it.id == id }
                    },
                    selectedTagIds = entry.safeTagIds.filter { id ->
                        tags.any { it.id == id }
                    }.toSet(),
                    projects = projects,
                    tags = tags
                )
            } else {
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        projects = projects,
                        tags = tags,
                        selectedProjectId = current.selectedProjectId?.takeIf { selectedId ->
                            projects.any { it.id == selectedId }
                        },
                        selectedTagIds = current.selectedTagIds.filter { selectedId ->
                            tags.any { it.id == selectedId }
                        }.toSet()
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}