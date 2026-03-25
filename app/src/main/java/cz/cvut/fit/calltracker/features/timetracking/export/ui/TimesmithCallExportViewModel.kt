package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.navigation.Route
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.cvut.fit.calltracker.features.timetracking.settings.TimeTrackingSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TimesmithCallExportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timesmithRepository: TimesmithRepository,
    private val matcher: PhoneNumberProjectMatcher,
    private val settings: TimeTrackingSettings,
    private val exportedCallsStore: ExportedCallsStore
) : ViewModel() {

    private val callLogId: String =
        savedStateHandle[Route.TimesmithCallExport.ARG_CALL_LOG_ID] ?: ""

    private val number: String =
        savedStateHandle[Route.TimesmithCallExport.ARG_NUMBER] ?: ""

    private val displayName: String =
        savedStateHandle[Route.TimesmithCallExport.ARG_DISPLAY_NAME] ?: ""

    private val dateMillis: Long =
        savedStateHandle[Route.TimesmithCallExport.ARG_DATE_MILLIS] ?: 0L

    private val durationSeconds: Long =
        savedStateHandle[Route.TimesmithCallExport.ARG_DURATION_SECONDS] ?: 0L

    private val _uiState = MutableStateFlow(TimesmithCallExportUiState())
    val uiState: StateFlow<TimesmithCallExportUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            if (!timesmithRepository.isLoggedIn()) {
                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    requiresLogin = true
                )
                return@launch
            }

            val startMillis = dateMillis.coerceAtLeast(0L)
            val endMillis = (dateMillis + durationSeconds.coerceAtLeast(0L) * 1000L)
                .coerceAtLeast(startMillis)

            val startIso = Instant.ofEpochMilli(startMillis).toString()
            val endIso = Instant.ofEpochMilli(endMillis).toString()

            try {
                val projects = timesmithRepository.getProjects()
                val tags = timesmithRepository.getTags()
                val mapping = matcher.resolveForNumber(number)

                val selectedProjectId = mapping?.projectId ?: settings.getDefaultProject()
                val selectedTagIds = (mapping?.tagIds ?: settings.getDefaultTags()).toSet()
                val billable = mapping?.billable ?: settings.isDefaultBillable()

                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    callLogId = callLogId,
                    number = number,
                    displayName = displayName,
                    description = buildDescription(displayName, number),
                    billable = billable,
                    startTimeIso = startIso,
                    endTimeIso = endIso,
                    startLabel = formatDateTime(startMillis),
                    endLabel = formatDateTime(endMillis),
                    selectedProjectId = selectedProjectId,
                    selectedTagIds = selectedTagIds,
                    availableProjects = projects,
                    availableTags = tags
                )
            } catch (_: Exception) {
                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    callLogId = callLogId,
                    number = number,
                    displayName = displayName,
                    description = buildDescription(displayName, number),
                    billable = settings.isDefaultBillable(),
                    startTimeIso = startIso,
                    endTimeIso = endIso,
                    startLabel = formatDateTime(startMillis),
                    endLabel = formatDateTime(endMillis),
                    selectedProjectId = settings.getDefaultProject(),
                    selectedTagIds = settings.getDefaultTags().toSet(),
                    errorMessage = "Failed to load Timesmith data"
                )
            }
        }
    }

    fun onDescriptionChanged(value: String) {
        _uiState.value = _uiState.value.copy(description = value)
    }

    fun onBillableChanged(value: Boolean) {
        _uiState.value = _uiState.value.copy(billable = value)
    }

    fun onProjectSelected(projectId: String?) {
        _uiState.value = _uiState.value.copy(selectedProjectId = projectId)
    }

    fun onTagToggled(tagId: String) {
        val current = _uiState.value.selectedTagIds.toMutableSet()
        if (!current.add(tagId)) {
            current.remove(tagId)
        }
        _uiState.value = _uiState.value.copy(selectedTagIds = current)
    }

    fun onErrorMessageShown() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun onSavedMessageShown() {
        _uiState.value = _uiState.value.copy(savedMessage = null)
    }

    fun onLoginNavigationHandled() {
        _uiState.value = _uiState.value.copy(requiresLogin = false)
    }

    fun onSaveCompletedHandled() {
        _uiState.value = _uiState.value.copy(saveCompleted = false)
    }

    fun onSaveClick() {
        val state = _uiState.value
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true, errorMessage = null)

            try {
                val created = timesmithRepository.createTimeEntry(
                    UpdateTimesmithTimeEntryRequest(
                        description = state.description.ifBlank { buildDescription(state.displayName, state.number) },
                        billable = state.billable,
                        startTime = state.startTimeIso,
                        endTime = state.endTimeIso,
                        projectId = state.selectedProjectId,
                        tagIds = state.selectedTagIds.toList()
                    )
                )

                exportedCallsStore.markExported(state.callLogId, created.id)

                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    savedMessage = "Call exported to Timesmith",
                    saveCompleted = true
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = "Failed to export call to Timesmith"
                )
            }
        }
    }

    private fun buildDescription(displayName: String, number: String): String {
        return when {
            displayName.isNotBlank() -> "Call - $displayName"
            number.isNotBlank() -> "Call - $number"
            else -> "Call"
        }
    }

    private fun formatDateTime(epochMillis: Long): String {
        return runCatching {
            val formatter = DateTimeFormatter.ofPattern(
                "d. M. yyyy HH:mm:ss",
                Locale.getDefault()
            )
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .format(formatter)
        }.getOrElse {
            Instant.ofEpochMilli(epochMillis).toString()
        }
    }
}