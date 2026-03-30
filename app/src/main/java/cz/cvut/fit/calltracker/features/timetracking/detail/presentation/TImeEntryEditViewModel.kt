package cz.cvut.fit.calltracker.features.timetracking.detail.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.navigation.Route
import cz.cvut.fit.calltracker.core.network.NetworkMonitor
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.CallTimeEntryMappingUpdater
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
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
    private val networkMonitor: NetworkMonitor,
    private val exportedCallsStore: ExportedCallsStore
) : ViewModel() {

    private val entryId: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_ENTRY_ID).orEmpty()

    private val mode: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_MODE)
            ?: Route.TimeEntryEdit.MODE_SINGLE

    private val groupEntryIds: List<String> =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_ENTRY_IDS)
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    private val groupTitleArg: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_GROUP_TITLE).orEmpty()

    private val groupStartTimeArg: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_GROUP_START_TIME).orEmpty()

    private val groupEndTimeArg: String =
        savedStateHandle.get<String>(Route.TimeEntryEdit.ARG_GROUP_END_TIME).orEmpty()

    private val groupDurationSecondsArg: Long =
        savedStateHandle.get<Long>(Route.TimeEntryEdit.ARG_GROUP_DURATION_SECONDS) ?: 0L

    private val isGroupEdit: Boolean =
        mode == Route.TimeEntryEdit.MODE_GROUP && groupEntryIds.isNotEmpty()

    private val _uiState = MutableStateFlow(
        TimeEntryEditUiState(
            isLoading = true,
            isGroupEdit = isGroupEdit,
            entryId = entryId,
            groupEntryIds = groupEntryIds,
            groupTitle = groupTitleArg,
            groupItemCount = groupEntryIds.size,
            groupStartTime = groupStartTimeArg,
            groupEndTime = groupEndTimeArg,
            groupDurationSeconds = groupDurationSecondsArg
        )
    )
    val uiState: StateFlow<TimeEntryEditUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var hasHydratedForm = false

    init {
        observeNetworkStatus()
        if (isGroupEdit) {
            observeGroupMetadata()
        } else {
            observeSingleEntryData()
        }
        load()
    }

    fun load() {
        if (!isGroupEdit && entryId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Missing time entry id."
                )
            }
            return
        }

        if (isGroupEdit && groupEntryIds.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Missing tracked call group."
                )
            }
            return
        }

        val hasCachedData = if (isGroupEdit) {
            _uiState.value.projects.isNotEmpty() || _uiState.value.tags.isNotEmpty()
        } else {
            _uiState.value.description.isNotBlank() ||
                    _uiState.value.startTime.isNotBlank() ||
                    _uiState.value.endTime.isNotBlank()
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !hasCachedData,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                if (isGroupEdit) {
                    loadGroupSnapshot()
                } else {
                    val cachedEntry = timesmithRepository.getCachedTrackedTimeEntry(entryId)
                    if (cachedEntry == null) {
                        timesmithRepository.getTimeEntry(entryId)
                    }
                }
            }.onFailure { throwable ->
                _uiState.update { current ->
                    val stillHasCachedData = if (isGroupEdit) {
                        current.projects.isNotEmpty() || current.tags.isNotEmpty()
                    } else {
                        current.description.isNotBlank() ||
                                current.startTime.isNotBlank() ||
                                current.endTime.isNotBlank()
                    }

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

    fun refreshMetadata() {
        if (_uiState.value.isRefreshingMetadata) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshingMetadata = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                timesmithRepository.refreshProjects(force = true)
                timesmithRepository.refreshTags(force = true)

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

                    val requiredTagId = current.requiredTagId?.takeIf { requiredId ->
                        refreshedTags.any { it.id == requiredId }
                    }

                    current.copy(
                        isRefreshingMetadata = false,
                        projects = refreshedProjects,
                        tags = refreshedTags,
                        selectedProjectId = keptProjectId,
                        selectedTagIds = keptTagIds,
                        requiredTagId = requiredTagId,
                        savedMessage = "Projects and tags refreshed"
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isRefreshingMetadata = false,
                        errorMessage = throwable.message ?: "Failed to refresh projects and tags."
                    )
                }
            }
        }
    }

    fun onDescriptionChanged(value: String) {
        if (_uiState.value.isGroupEdit) return

        _uiState.update {
            it.copy(
                description = value.take(DESCRIPTION_MAX_LENGTH),
                savedMessage = null
            )
        }
    }

    fun onStartTimeChanged(value: String) {
        if (_uiState.value.isGroupEdit) return

        _uiState.update {
            it.copy(
                startTime = value.trim(),
                savedMessage = null
            )
        }
    }

    fun onEndTimeChanged(value: String) {
        if (_uiState.value.isGroupEdit) return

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
        if (_uiState.value.isGroupEdit) {
            saveGroupChanges(onSaved)
        } else {
            saveSingleEntry(onSaved)
        }
    }

    fun onDeleteClick(onDeleted: () -> Unit) {
        if (_uiState.value.isGroupEdit) {
            deleteGroupEntries(onDeleted)
        } else {
            deleteSingleEntry(onDeleted)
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

    private fun observeSingleEntryData() {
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
                    isGroupEdit = false,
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

    private fun observeGroupMetadata() {
        observeJob?.cancel()
        observeJob = combine(
            timesmithRepository.observeProjects(),
            timesmithRepository.observeTags()
        ) { projects, tags ->
            projects to tags
        }.onEach { (projects, tags) ->
            val requiredTag = tags.firstOrNull {
                it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
            }

            _uiState.update { current ->
                val selectedTagIds = current.selectedTagIds
                    .filter { id -> tags.any { it.id == id } }
                    .toMutableSet()

                if (requiredTag != null && selectedTagIds.contains(requiredTag.id)) {
                    selectedTagIds.add(requiredTag.id)
                }

                current.copy(
                    isLoading = current.isLoading && current.selectedProjectId == null && current.selectedTagIds.isEmpty(),
                    projects = projects,
                    tags = tags,
                    requiredTagId = requiredTag?.id,
                    selectedProjectId = current.selectedProjectId?.takeIf { selectedId ->
                        projects.any { it.id == selectedId }
                    },
                    selectedTagIds = selectedTagIds
                )
            }
        }.launchIn(viewModelScope)
    }

    private suspend fun loadGroupSnapshot() {
        val entries = getEntriesForGroup(groupEntryIds)
        val first = entries.firstOrNull()

        val requiredTagId = _uiState.value.tags.firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.id

        val selectedTagIds = first?.safeTagIds
            .orEmpty()
            .filter { tagId -> _uiState.value.tags.any { it.id == tagId } }
            .toMutableSet()

        if (requiredTagId != null && first?.safeTagIds?.contains(requiredTagId) == true) {
            selectedTagIds.add(requiredTagId)
        }

        _uiState.update { current ->
            current.copy(
                isLoading = false,
                selectedProjectId = first?.projectId?.takeIf { projectId ->
                    current.projects.any { it.id == projectId }
                },
                selectedTagIds = selectedTagIds,
                billable = first?.billable ?: current.billable,
                groupTitle = current.groupTitle.ifBlank { first?.description.orEmpty() },
                groupItemCount = if (current.groupEntryIds.isNotEmpty()) current.groupEntryIds.size else entries.size,
                groupStartTime = current.groupStartTime.ifBlank { first?.startTime.orEmpty() },
                groupEndTime = current.groupEndTime.ifBlank { first?.endTime.orEmpty() }
            )
        }
    }

    private fun saveSingleEntry(onSaved: () -> Unit) {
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

    private fun saveGroupChanges(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.groupEntryIds.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                val entries = getEntriesForGroup(state.groupEntryIds)
                require(entries.isNotEmpty()) { "Tracked call group could not be loaded." }

                entries.forEach { entry ->
                    val updatedEntry = timesmithRepository.updateTimeEntry(
                        id = entry.id,
                        request = UpdateTimesmithTimeEntryRequest(
                            description = entry.description.orEmpty(),
                            billable = state.billable,
                            startTime = entry.startTime,
                            endTime = entry.endTime.orEmpty(),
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
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Tracked call group saved."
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

    private fun deleteSingleEntry(onDeleted: () -> Unit) {
        val state = _uiState.value
        if (state.entryId.isBlank()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                timesmithRepository.deleteTimeEntry(state.entryId)
                exportedCallsStore.unmarkExportedByTimeEntryIds(listOf(state.entryId))
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Time entry deleted."
                    )
                }
                onDeleted()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = mapDeleteErrorMessage(throwable)
                    )
                }
            }
        }
    }

    private fun deleteGroupEntries(onDeleted: () -> Unit) {
        val entryIds = _uiState.value.groupEntryIds.distinct()
        if (entryIds.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }

            runCatching {
                entryIds.forEach { entryId ->
                    timesmithRepository.deleteTimeEntry(entryId)
                }
                exportedCallsStore.unmarkExportedByTimeEntryIds(entryIds)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedMessage = "Tracked call group deleted."
                    )
                }
                onDeleted()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = mapDeleteErrorMessage(throwable)
                    )
                }
            }
        }
    }

    private suspend fun getEntriesForGroup(entryIds: List<String>): List<TimesmithTimeEntry> {
        return entryIds.mapNotNull { id ->
            timesmithRepository.getCachedTrackedTimeEntry(id)
                ?: runCatching { timesmithRepository.getTimeEntry(id) }.getOrNull()
        }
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

    private fun mapDeleteErrorMessage(throwable: Throwable): String {
        return when (throwable) {
            is IOException -> "No internet connection. Time entry was not deleted."
            is HttpException -> {
                if (throwable.code() in 500..599) {
                    "Timesmith is temporarily unavailable."
                } else {
                    "Failed to delete time entry."
                }
            }
            else -> throwable.message ?: "Failed to delete time entry."
        }
    }

    private companion object {
        private const val DESCRIPTION_MAX_LENGTH = 120
    }
}