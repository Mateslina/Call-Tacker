package cz.cvut.fit.calltracker.features.timetracking.detail.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.navigation.Route
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.CallTimeEntryMappingUpdater
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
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
import retrofit2.HttpException

@HiltViewModel
class TimeEntryEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timesmithRepository: TimesmithRepository,
    private val callTimeEntryMappingUpdater: CallTimeEntryMappingUpdater,
    private val networkMonitor: NetworkMonitor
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
        observeNetworkStatus()
        observeCachedData()
        load()
    }

    fun load() {
        if (entryId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Missing time entry id."
                )
            }
            return
        }

        val hasCachedData = _uiState.value.description.isNotBlank() ||
                _uiState.value.startTime.isNotBlank() ||
                _uiState.value.endTime.isNotBlank()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !hasCachedData,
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
                _uiState.update { current ->
                    val stillHasCachedData = current.description.isNotBlank() ||
                            current.startTime.isNotBlank() ||
                            current.endTime.isNotBlank()

                    current.copy(
                        isLoading = false,
                        errorMessage = if (stillHasCachedData) {
                            mapLoadErrorMessage(throwable)
                        } else {
                            throwable.message ?: "Failed to load time entry detail."
                        }
                    )
                }
            }
        }
    }

    fun onDescriptionChanged(value: String) {
        _uiState.update {
            it.copy(
                description = value.take(DESCRIPTION_MAX_LENGTH),
                savedMessage = null
            )
        }
    }

    fun onStartTimeChanged(value: String) {
        _uiState.update {
            it.copy(
                startTime = value.trim(),
                savedMessage = null
            )
        }
    }

    fun onEndTimeChanged(value: String) {
        _uiState.update {
            it.copy(
                endTime = value.trim(),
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
            if (tagId == state.requiredTagId) {
                return@update state
            }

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

        if (state.startTime.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Start time cannot be empty.")
            }
            return
        }

        if (state.endTime.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "End time cannot be empty.")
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
                        savedMessage = "Time entry saved."
                    )
                }
                onSaved()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = mapSaveErrorMessage(throwable)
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

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            networkMonitor.observeIsOnline().collect { isOnline ->
                _uiState.update {
                    it.copy(isOffline = !isOnline)
                }
            }
        }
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
            val requiredTag = tags.firstOrNull {
                it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
            }

            if (entry == null) {
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        projects = projects,
                        tags = tags,
                        requiredTagId = requiredTag?.id
                    )
                }
                return@onEach
            }

            if (!hasHydratedForm) {
                hasHydratedForm = true

                val selectedTagIds = entry.safeTagIds
                    .filter { id -> tags.any { it.id == id } }
                    .toMutableSet()
                    .apply {
                        if (requiredTag != null && entry.safeTagIds.contains(requiredTag.id)) {
                            add(requiredTag.id)
                        }
                    }

                _uiState.value = TimeEntryEditUiState(
                    isLoading = false,
                    isOffline = _uiState.value.isOffline,
                    entryId = entry.id,
                    description = entry.description.orEmpty(),
                    billable = entry.billable,
                    startTime = entry.startTime,
                    endTime = entry.endTime.orEmpty(),
                    selectedProjectId = entry.projectId?.takeIf { id ->
                        projects.any { it.id == id }
                    },
                    selectedTagIds = selectedTagIds,
                    projects = projects,
                    tags = tags,
                    requiredTagId = requiredTag?.id
                )
            } else {
                _uiState.update { current ->
                    val validatedSelectedTagIds = current.selectedTagIds
                        .filter { selectedId -> tags.any { it.id == selectedId } }
                        .toMutableSet()

                    if (requiredTag != null && validatedSelectedTagIds.contains(requiredTag.id)) {
                        validatedSelectedTagIds.add(requiredTag.id)
                    }

                    current.copy(
                        isLoading = false,
                        projects = projects,
                        tags = tags,
                        requiredTagId = requiredTag?.id,
                        selectedProjectId = current.selectedProjectId?.takeIf { selectedId ->
                            projects.any { it.id == selectedId }
                        },
                        selectedTagIds = validatedSelectedTagIds
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    private fun mapLoadErrorMessage(throwable: Throwable): String {
        return when (throwable) {
            is IOException -> "No internet connection. Showing cached data."
            is HttpException -> {
                if (throwable.code() in 500..599) {
                    "Timesmith is temporarily unavailable."
                } else {
                    "Failed to refresh time entry detail."
                }
            }
            else -> throwable.message ?: "Failed to load time entry detail."
        }
    }

    private fun mapSaveErrorMessage(throwable: Throwable): String {
        return when (throwable) {
            is IOException -> "No internet connection. Changes were not saved."
            is HttpException -> {
                if (throwable.code() in 500..599) {
                    "Timesmith is temporarily unavailable."
                } else {
                    "Failed to save time entry."
                }
            }
            else -> throwable.message ?: "Failed to save time entry."
        }
    }

    private companion object {
        private const val DESCRIPTION_MAX_LENGTH = 120
    }
}