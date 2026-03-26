package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.navigation.Route
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_COLOR
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.cvut.fit.calltracker.features.timetracking.settings.TimeTrackingSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@HiltViewModel
class TimesmithCallExportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timesmithRepository: TimesmithRepository,
    private val matcher: PhoneNumberProjectMatcher,
    private val settings: TimeTrackingSettings,
    private val exportedCallsStore: ExportedCallsStore
) : ViewModel() {

    private val exportCalls: List<ExportCallItem> = parseExportCalls(savedStateHandle)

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

            val allCalls = exportCalls
            if (allCalls.isEmpty()) {
                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    errorMessage = "No call data available for export"
                )
                return@launch
            }

            val sortedByTime = allCalls.sortedBy { it.dateMillis }
            val firstCall = sortedByTime.first()
            val lastCall = sortedByTime.last()

            val startMillis = firstCall.dateMillis.coerceAtLeast(0L)
            val endMillis = (
                    lastCall.dateMillis +
                            lastCall.durationSeconds.coerceAtLeast(0L) * 1000L
                    ).coerceAtLeast(startMillis)

            val startIso = Instant.ofEpochMilli(startMillis).toString()
            val endIso = Instant.ofEpochMilli(endMillis).toString()

            val representativeNumber = resolveRepresentativeNumber(allCalls)
            val representativeDisplayName = resolveRepresentativeDisplayName(allCalls)
            val isGroupExport = allCalls.size > 1

            val callItems = allCalls
                .sortedByDescending { it.dateMillis }
                .map { call ->
                    TimesmithExportCallItemUi(
                        callLogId = call.callLogId,
                        number = call.number,
                        displayName = call.displayName,
                        dateMillis = call.dateMillis,
                        durationSeconds = call.durationSeconds,
                        formattedDateTime = formatDateTime(call.dateMillis),
                        formattedDuration = formatDuration(call.durationSeconds),
                        isAlreadyExported = exportedCallsStore.isExported(call.callLogId)
                    )
                }

            val selectedPendingIds = callItems
                .filterNot { it.isAlreadyExported }
                .map { it.callLogId }
                .toSet()

            val pendingCallsCount = callItems.count { !it.isAlreadyExported }
            val alreadyExportedCount = callItems.count { it.isAlreadyExported }

            try {
                val projects = timesmithRepository.getProjects()
                val existingTags = timesmithRepository.getTags()
                val requiredTag = ensureRequiredSyncTag(existingTags)
                val availableTags = ensureTagListed(existingTags, requiredTag)

                val mapping = representativeNumber
                    ?.takeIf { it.isNotBlank() }
                    ?.let { matcher.resolveForNumber(it) }

                val selectedProjectId = mapping?.projectId ?: settings.getDefaultProject()
                val userSelectedTagIds = (mapping?.tagIds ?: settings.getDefaultTags())
                    .filter { it.isNotBlank() && it != requiredTag.id }
                    .toSet()

                val billable = mapping?.billable ?: settings.isDefaultBillable()

                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    callLogId = firstCall.callLogId,
                    number = representativeNumber.orEmpty(),
                    displayName = representativeDisplayName.orEmpty(),
                    description = buildDescription(
                        isGroupExport = isGroupExport,
                        displayName = representativeDisplayName.orEmpty(),
                        number = representativeNumber.orEmpty()
                    ),
                    billable = billable,
                    startTimeIso = startIso,
                    endTimeIso = endIso,
                    startLabel = formatDateTime(startMillis),
                    endLabel = formatDateTime(endMillis),
                    durationLabel = formatDuration(
                        sortedByTime.sumOf { it.durationSeconds.coerceAtLeast(0L) }
                    ),
                    isGroupExport = isGroupExport,
                    totalCallsCount = allCalls.size,
                    pendingCallsCount = pendingCallsCount,
                    alreadyExportedCallsCount = alreadyExportedCount,
                    callItems = callItems,
                    selectedCallLogIds = selectedPendingIds,
                    selectedProjectId = selectedProjectId,
                    selectedTagIds = userSelectedTagIds + requiredTag.id,
                    availableProjects = projects,
                    availableTags = availableTags,
                    requiredTagId = requiredTag.id
                )
            } catch (throwable: Exception) {
                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    callLogId = firstCall.callLogId,
                    number = representativeNumber.orEmpty(),
                    displayName = representativeDisplayName.orEmpty(),
                    description = buildDescription(
                        isGroupExport = isGroupExport,
                        displayName = representativeDisplayName.orEmpty(),
                        number = representativeNumber.orEmpty()
                    ),
                    billable = settings.isDefaultBillable(),
                    startTimeIso = startIso,
                    endTimeIso = endIso,
                    startLabel = formatDateTime(startMillis),
                    endLabel = formatDateTime(endMillis),
                    durationLabel = formatDuration(
                        sortedByTime.sumOf { it.durationSeconds.coerceAtLeast(0L) }
                    ),
                    isGroupExport = isGroupExport,
                    totalCallsCount = allCalls.size,
                    pendingCallsCount = pendingCallsCount,
                    alreadyExportedCallsCount = alreadyExportedCount,
                    callItems = callItems,
                    selectedCallLogIds = selectedPendingIds,
                    selectedProjectId = settings.getDefaultProject(),
                    selectedTagIds = settings.getDefaultTags().toSet(),
                    errorMessage = throwable.message ?: "Failed to load Timesmith data"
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
        val current = _uiState.value
        if (tagId.isBlank() || tagId == current.requiredTagId) return

        val updated = current.selectedTagIds.toMutableSet()

        if (updated.contains(tagId)) {
            updated.remove(tagId)
        } else {
            updated.add(tagId)
        }

        current.requiredTagId?.let(updated::add)

        _uiState.value = current.copy(selectedTagIds = updated)
    }

    fun onCallSelectionToggled(callLogId: String) {
        val current = _uiState.value
        val item = current.callItems.firstOrNull { it.callLogId == callLogId } ?: return
        if (item.isAlreadyExported) return

        val updated = current.selectedCallLogIds.toMutableSet()
        if (updated.contains(callLogId)) {
            updated.remove(callLogId)
        } else {
            updated.add(callLogId)
        }

        _uiState.value = current.copy(selectedCallLogIds = updated)
    }

    fun onSelectAllPending() {
        val current = _uiState.value
        val allPendingIds = current.callItems
            .filterNot { it.isAlreadyExported }
            .map { it.callLogId }
            .toSet()

        _uiState.value = current.copy(selectedCallLogIds = allPendingIds)
    }

    fun onUnselectAllPending() {
        _uiState.value = _uiState.value.copy(selectedCallLogIds = emptySet())
    }

    fun onErrorMessageShown() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun onSavedMessageShown() {
        _uiState.value = _uiState.value.copy(savedMessage = null)
    }

    fun onSaveCompletedHandled() {
        _uiState.value = _uiState.value.copy(saveCompleted = false)
    }

    fun onSaveClick() {
        val state = _uiState.value
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.value = state.copy(
                isSaving = true,
                errorMessage = null,
                savedMessage = null
            )

            val callsToExport = exportCalls.filter { call ->
                call.callLogId in state.selectedCallLogIds &&
                        !exportedCallsStore.isExported(call.callLogId)
            }

            if (callsToExport.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    savedMessage = if (state.isGroupExport) {
                        "No calls selected for export"
                    } else {
                        "This call is already exported"
                    }
                )
                return@launch
            }

            val requiredTag = try {
                ensureRequiredSyncTag(state.availableTags)
            } catch (throwable: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = throwable.message
                        ?: "CallTracker tag is missing and could not be created"
                )
                return@launch
            }

            val exportTagIds = state.selectedTagIds
                .filter { it.isNotBlank() && it != requiredTag.id }
                .toMutableSet()
                .apply { add(requiredTag.id) }
                .toList()

            val persistentTagIds = exportTagIds.filter { it != requiredTag.id }

            _uiState.value = _uiState.value.copy(
                requiredTagId = requiredTag.id,
                selectedTagIds = exportTagIds.toSet(),
                availableTags = ensureTagListed(state.availableTags, requiredTag)
            )

            val createdEntries = LinkedHashMap<String, String>()
            var failedCount = 0

            callsToExport.forEach { call ->
                try {
                    val startMillis = call.dateMillis.coerceAtLeast(0L)
                    val endMillis = (
                            call.dateMillis +
                                    call.durationSeconds.coerceAtLeast(0L) * 1000L
                            ).coerceAtLeast(startMillis)

                    val created = timesmithRepository.createTimeEntry(
                        UpdateTimesmithTimeEntryRequest(
                            description = state.description.ifBlank {
                                buildSingleCallDescription(
                                    displayName = call.displayName,
                                    number = call.number
                                )
                            },
                            billable = state.billable,
                            startTime = Instant.ofEpochMilli(startMillis).toString(),
                            endTime = Instant.ofEpochMilli(endMillis).toString(),
                            projectId = state.selectedProjectId,
                            tagIds = exportTagIds
                        )
                    )

                    createdEntries[call.callLogId] = created.id
                } catch (_: Exception) {
                    failedCount++
                }
            }

            if (createdEntries.isNotEmpty()) {
                exportedCallsStore.markExported(createdEntries)

                exportCalls
                    .map { it.number.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .forEach { number ->
                        matcher.saveMapping(
                            number = number,
                            projectId = state.selectedProjectId,
                            tagIds = persistentTagIds,
                            billable = state.billable
                        )
                    }
            }

            val updatedCallItems = _uiState.value.callItems.map { item ->
                if (item.callLogId in createdEntries.keys) {
                    item.copy(isAlreadyExported = true)
                } else {
                    item
                }
            }

            val updatedSelectedIds = _uiState.value.selectedCallLogIds - createdEntries.keys
            val newPendingCount = updatedCallItems.count { !it.isAlreadyExported }
            val newAlreadyExportedCount = updatedCallItems.count { it.isAlreadyExported }
            val successCount = createdEntries.size

            when {
                successCount > 0 && failedCount == 0 -> {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        pendingCallsCount = newPendingCount,
                        alreadyExportedCallsCount = newAlreadyExportedCount,
                        callItems = updatedCallItems,
                        selectedCallLogIds = updatedSelectedIds,
                        savedMessage = if (state.isGroupExport) {
                            "$successCount calls exported to Timesmith"
                        } else {
                            "Call exported to Timesmith"
                        },
                        saveCompleted = true
                    )
                }

                successCount > 0 -> {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        pendingCallsCount = newPendingCount,
                        alreadyExportedCallsCount = newAlreadyExportedCount,
                        callItems = updatedCallItems,
                        selectedCallLogIds = updatedSelectedIds,
                        savedMessage = "$successCount calls exported to Timesmith",
                        errorMessage = "Failed to export $failedCount calls"
                    )
                }

                else -> {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        errorMessage = if (state.isGroupExport) {
                            "Failed to export calls to Timesmith"
                        } else {
                            "Failed to export call to Timesmith"
                        }
                    )
                }
            }
        }
    }

    private suspend fun ensureRequiredSyncTag(
        existingTags: List<TimesmithTag>
    ): TimesmithTag {
        return existingTags.firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        } ?: timesmithRepository.createTag(
            name = CALL_TRACKER_SYNC_TAG_NAME,
            color = CALL_TRACKER_SYNC_TAG_COLOR
        )
    }

    private fun ensureTagListed(
        existingTags: List<TimesmithTag>,
        requiredTag: TimesmithTag
    ): List<TimesmithTag> {
        return if (existingTags.any { it.id == requiredTag.id }) {
            existingTags
        } else {
            listOf(requiredTag) + existingTags
        }
    }

    private fun parseExportCalls(savedStateHandle: SavedStateHandle): List<ExportCallItem> {
        val jsonPayload = listOf(
            Route.TimesmithCallExport.ARG_CALLS_PAYLOAD,
            "callsJson",
            "entriesJson",
            "callEntriesJson",
            "calls"
        ).firstNotNullOfOrNull { key ->
            savedStateHandle.get<String>(key)?.takeIf { it.isNotBlank() }
        }

        if (!jsonPayload.isNullOrBlank()) {
            parseCallsJson(jsonPayload).takeIf { it.isNotEmpty() }?.let { return it }
        }

        val callLogId: String =
            savedStateHandle[Route.TimesmithCallExport.ARG_CALL_LOG_ID] ?: ""

        val number: String =
            savedStateHandle[Route.TimesmithCallExport.ARG_NUMBER] ?: ""

        val displayName: String =
            savedStateHandle[Route.TimesmithCallExport.ARG_DISPLAY_NAME] ?: ""

        val dateMillis: Long =
            savedStateHandle[Route.TimesmithCallExport.ARG_DATE_MILLIS] ?: 0L

        val durationSeconds: Long =
            savedStateHandle[Route.TimesmithCallExport.ARG_DURATION_SECONDS] ?: 0L

        if (callLogId.isBlank() && number.isBlank() && dateMillis <= 0L) {
            return emptyList()
        }

        return listOf(
            ExportCallItem(
                callLogId = callLogId,
                number = number,
                displayName = displayName,
                dateMillis = dateMillis,
                durationSeconds = durationSeconds
            )
        )
    }

    private fun parseCallsJson(raw: String): List<ExportCallItem> {
        val decoded = runCatching {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        }.getOrElse { raw }

        return runCatching {
            when {
                decoded.trim().startsWith("[") -> parseCallArray(JSONArray(decoded))
                decoded.trim().startsWith("{") -> {
                    val root = JSONObject(decoded)
                    when {
                        root.has("entries") -> parseCallArray(root.optJSONArray("entries") ?: JSONArray())
                        root.has("calls") -> parseCallArray(root.optJSONArray("calls") ?: JSONArray())
                        else -> listOfNotNull(parseCallObject(root))
                    }
                }

                else -> emptyList()
            }
        }.getOrElse {
            emptyList()
        }
    }

    private fun parseCallArray(array: JSONArray): List<ExportCallItem> {
        val result = ArrayList<ExportCallItem>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            parseCallObject(item)?.let(result::add)
        }
        return result
    }

    private fun parseCallObject(obj: JSONObject): ExportCallItem? {
        val callLogId = obj.optString(Route.TimesmithCallExport.ARG_CALL_LOG_ID)
            .ifBlank { obj.optString("id") }

        val number = obj.optString(Route.TimesmithCallExport.ARG_NUMBER)
            .ifBlank { obj.optString("phoneNumber") }

        val displayName = obj.optString(Route.TimesmithCallExport.ARG_DISPLAY_NAME)
            .ifBlank { obj.optString("name") }
            .ifBlank { obj.optString("contactName") }

        val dateMillis = when {
            obj.has(Route.TimesmithCallExport.ARG_DATE_MILLIS) ->
                obj.optLong(Route.TimesmithCallExport.ARG_DATE_MILLIS)

            obj.has("startMillis") ->
                obj.optLong("startMillis")

            obj.has("date") ->
                obj.optLong("date")

            else -> 0L
        }

        val durationSeconds = when {
            obj.has(Route.TimesmithCallExport.ARG_DURATION_SECONDS) ->
                obj.optLong(Route.TimesmithCallExport.ARG_DURATION_SECONDS)

            obj.has("duration") ->
                obj.optLong("duration")

            obj.has("seconds") ->
                obj.optLong("seconds")

            else -> 0L
        }

        if (callLogId.isBlank() && number.isBlank() && dateMillis <= 0L) return null

        return ExportCallItem(
            callLogId = callLogId,
            number = number,
            displayName = displayName,
            dateMillis = dateMillis,
            durationSeconds = durationSeconds
        )
    }

    private fun resolveRepresentativeNumber(calls: List<ExportCallItem>): String? {
        val uniqueNumbers = calls.map { it.number.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return when {
            uniqueNumbers.isEmpty() -> null
            uniqueNumbers.size == 1 -> uniqueNumbers.first()
            else -> null
        }
    }

    private fun resolveRepresentativeDisplayName(calls: List<ExportCallItem>): String? {
        val uniqueNames = calls.map { it.displayName.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return when {
            uniqueNames.isEmpty() -> null
            uniqueNames.size == 1 -> uniqueNames.first()
            else -> null
        }
    }

    private fun buildDescription(
        isGroupExport: Boolean,
        displayName: String,
        number: String
    ): String {
        return when {
            isGroupExport && displayName.isNotBlank() -> "Calls - $displayName"
            isGroupExport && number.isNotBlank() -> "Calls - $number"
            isGroupExport -> "Calls"
            displayName.isNotBlank() -> "Call - $displayName"
            number.isNotBlank() -> "Call - $number"
            else -> "Call"
        }
    }

    private fun buildSingleCallDescription(
        displayName: String,
        number: String
    ): String {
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

    private fun formatDuration(durationSeconds: Long): String {
        val safeDuration = durationSeconds.coerceAtLeast(0L)
        val hours = safeDuration / 3600
        val minutes = (safeDuration % 3600) / 60
        val seconds = safeDuration % 60

        return when {
            hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    private data class ExportCallItem(
        val callLogId: String,
        val number: String,
        val displayName: String,
        val dateMillis: Long,
        val durationSeconds: Long
    )
}