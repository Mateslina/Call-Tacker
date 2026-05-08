package cz.jagu.calltracker.features.timetracking.export.presentation

import android.provider.CallLog
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.jagu.calltracker.core.navigation.Route
import cz.jagu.calltracker.core.network.NetworkMonitor
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.TimesmithProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithTag
import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry
import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import cz.jagu.calltracker.features.settings.domain.formatTimeEntryIdentity
import cz.jagu.calltracker.features.timetracking.TimeEntryAssignmentResolver
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_COLOR
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.jagu.calltracker.features.timetracking.export.ExportedCallsStore
import cz.jagu.calltracker.features.timetracking.export.domain.CallExportRepository
import cz.jagu.calltracker.features.timetracking.export.model.CallExportBatchResult
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.LinkedHashMap
import java.util.Locale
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
import org.json.JSONArray
import org.json.JSONObject

@HiltViewModel
class TimesmithCallExportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timesmithRepository: TimesmithRepository,
    private val callExportRepository: CallExportRepository,
    private val matcher: PhoneNumberProjectMatcher,
    private val settings: TimeTrackingSettings,
    private val exportedCallsStore: ExportedCallsStore,
    private val networkMonitor: NetworkMonitor,
    private val assignmentResolver: TimeEntryAssignmentResolver
) : ViewModel() {

    private val exportCalls: List<ExportCallItem> = parseExportCalls(savedStateHandle)

    private val _uiState = MutableStateFlow(TimesmithCallExportUiState())
    val uiState: StateFlow<TimesmithCallExportUiState> = _uiState.asStateFlow()

    private var metadataJob: Job? = null

    init {
        observeNetworkStatus()
        observeCachedMetadata()
        load()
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
            if (!timesmithRepository.isLoggedIn()) {
                _uiState.value = TimesmithCallExportUiState(
                    isLoading = false,
                    requiresLogin = true
                )
                return@launch
            }

            runCatching {
                timesmithRepository.refreshIntegrations(force = false)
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

            val mapping = representativeNumber
                ?.takeIf { it.isNotBlank() }
                ?.let { matcher.resolveForNumber(it) }

            val initialProjectIdFromMapping = mapping?.projectId ?: settings.getDefaultProject()
            val initialUserTagIdsFromMapping = (mapping?.tagIds ?: settings.getDefaultTags())
                .filter { it.isNotBlank() }
                .toSet()

            val billable = mapping?.billable ?: settings.isDefaultBillable()

            _uiState.value = TimesmithCallExportUiState(
                isLoading = false,
                isOffline = _uiState.value.isOffline,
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
                selectedProjectId = initialProjectIdFromMapping,
                selectedTagIds = initialUserTagIdsFromMapping,
                errorMessage = null,
                savedMessage = null,
                saveCompleted = false
            )

            val cachedProjects = timesmithRepository.getCachedProjects()
            val cachedTags = timesmithRepository.getCachedTags()

            val cachedRequiredTag = cachedTags.firstOrNull {
                it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
            }

            val cachedResolvedProjectId = when {
                initialProjectIdFromMapping != null &&
                        cachedProjects.any { it.id == initialProjectIdFromMapping } -> {
                    initialProjectIdFromMapping
                }

                else -> null
            }

            val cachedResolvedTagIds = initialUserTagIdsFromMapping
                .filter { selectedId -> cachedTags.any { it.id == selectedId } }
                .toMutableSet()
                .apply {
                    if (cachedRequiredTag != null) add(cachedRequiredTag.id)
                }

            _uiState.update {
                it.copy(
                    availableProjects = cachedProjects,
                    availableTags = ensureRequiredTagListed(cachedTags, cachedRequiredTag),
                    selectedProjectId = cachedResolvedProjectId,
                    selectedTagIds = cachedResolvedTagIds,
                    requiredTagId = cachedRequiredTag?.id,
                    errorMessage = null
                )
            }
        }
    }

    fun refreshMetadata() {
        if (_uiState.value.isRefreshingMetadata) return
        if (_uiState.value.requiresLogin) return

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
                timesmithRepository.refreshIntegrations(force = true)

                val refreshedProjects = timesmithRepository.getCachedProjects()
                val refreshedTags = timesmithRepository.getCachedTags()

                refreshedProjects to refreshedTags
            }.onSuccess { (refreshedProjects, refreshedTags) ->
                _uiState.update { current ->
                    val refreshedRequiredTag = refreshedTags.firstOrNull {
                        it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
                    }

                    val keptProjectId = current.selectedProjectId?.takeIf { selectedId ->
                        refreshedProjects.any { it.id == selectedId }
                    }

                    val keptTagIds = current.selectedTagIds
                        .filterTo(mutableSetOf()) { selectedId ->
                            refreshedTags.any { it.id == selectedId }
                        }
                        .apply {
                            refreshedRequiredTag?.id?.let(::add)
                        }

                    current.copy(
                        isRefreshingMetadata = false,
                        availableProjects = refreshedProjects,
                        availableTags = ensureRequiredTagListed(refreshedTags, refreshedRequiredTag),
                        selectedProjectId = keptProjectId,
                        selectedTagIds = keptTagIds,
                        requiredTagId = refreshedRequiredTag?.id,
                        savedMessage = "Projects, tags and integrations refreshed"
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
                availableTags = ensureTagListed(_uiState.value.availableTags, requiredTag)
            )

            val explicitIntegrationAssignments = state.number
                .takeIf { it.isNotBlank() }
                ?.let { number ->
                    runCatching {
                        matcher.resolveForNumber(number)?.integrationAssignments.orEmpty()
                    }.getOrDefault(emptyList())
                }
                .orEmpty()

            val selectedAssignment = assignmentResolver.resolveForSelectedAssignment(
                projectId = state.selectedProjectId,
                tagIds = exportTagIds,
                billable = state.billable,
                explicitIntegrationAssignments = explicitIntegrationAssignments,
                requiredSyncTagId = requiredTag.id
            )

            val domainCalls = callsToExport.map { call ->
                call.toDomainCallLogEntry()
            }

            val result = try {
                callExportRepository.exportCalls(
                    calls = domainCalls,
                    projectId = selectedAssignment.projectId,
                    tagIds = selectedAssignment.safeTagIds,
                    description = state.description,
                    billable = selectedAssignment.billable,
                    integrationAssignments = selectedAssignment.safeIntegrationAssignments
                )
            } catch (throwable: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = throwable.message ?: "Failed to export calls to Timesmith"
                )
                return@launch
            }

            applyExportResult(
                state = state,
                callsToExport = callsToExport,
                result = result,
                persistentTagIds = persistentTagIds,
                integrationAssignments = selectedAssignment.safeIntegrationAssignments
            )
        }
    }

    private suspend fun applyExportResult(
        state: TimesmithCallExportUiState,
        callsToExport: List<ExportCallItem>,
        result: CallExportBatchResult,
        persistentTagIds: List<String>,
        integrationAssignments: List<TimeEntryIntegrationAssignment>
    ) {
        if (result.exportedCallLogIds.isNotEmpty()) {
            val exportedMap = LinkedHashMap<String, String>()
            result.exportedEntryIdsByCallLogId.forEach { (callLogId, entryId) ->
                if (callLogId.isNotBlank() && entryId.isNotBlank()) {
                    exportedMap[callLogId] = entryId
                }
            }

            if (exportedMap.isNotEmpty()) {
                exportedCallsStore.markExported(exportedMap)
            }
        }

        val acceptedCallLogIds = result.exportedCallLogIds + result.queuedCallLogIds
        if (acceptedCallLogIds.isNotEmpty()) {
            callsToExport
                .filter { it.callLogId in acceptedCallLogIds }
                .map { it.number.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .forEach { number ->
                    matcher.saveMapping(
                        number = number,
                        projectId = state.selectedProjectId,
                        tagIds = persistentTagIds,
                        billable = state.billable,
                        integrationAssignments = integrationAssignments
                    )
                }
        }

        val updatedCallItems = _uiState.value.callItems.map { item ->
            if (item.callLogId in result.exportedCallLogIds) {
                item.copy(isAlreadyExported = true)
            } else {
                item
            }
        }

        val updatedSelectedIds = _uiState.value.selectedCallLogIds -
                result.exportedCallLogIds -
                result.queuedCallLogIds

        val newPendingCount = updatedCallItems.count { !it.isAlreadyExported }
        val newAlreadyExportedCount = updatedCallItems.count { it.isAlreadyExported }

        val successCount = result.exportedCallLogIds.size
        val queuedCount = result.queuedCallLogIds.size
        val failedCount = result.failedCallLogIds.size

        val savedMessage = buildSavedMessage(
            isGroupExport = state.isGroupExport,
            successCount = successCount,
            queuedCount = queuedCount
        )

        val errorMessage = buildErrorMessage(
            isGroupExport = state.isGroupExport,
            failedCount = failedCount,
            successCount = successCount,
            queuedCount = queuedCount
        )

        _uiState.value = _uiState.value.copy(
            isSaving = false,
            pendingCallsCount = newPendingCount,
            alreadyExportedCallsCount = newAlreadyExportedCount,
            callItems = updatedCallItems,
            selectedCallLogIds = updatedSelectedIds,
            savedMessage = savedMessage,
            errorMessage = errorMessage,
            saveCompleted = successCount > 0 || queuedCount > 0
        )
    }

    private fun buildSavedMessage(
        isGroupExport: Boolean,
        successCount: Int,
        queuedCount: Int
    ): String? {
        return when {
            successCount > 0 && queuedCount == 0 -> {
                if (isGroupExport) {
                    "$successCount calls exported to Timesmith"
                } else {
                    "Call exported to Timesmith"
                }
            }

            successCount == 0 && queuedCount > 0 -> {
                if (isGroupExport) {
                    "$queuedCount calls queued for sync"
                } else {
                    "Call queued for sync"
                }
            }

            successCount > 0 && queuedCount > 0 -> {
                "Exported $successCount calls, queued $queuedCount"
            }

            else -> null
        }
    }

    private fun buildErrorMessage(
        isGroupExport: Boolean,
        failedCount: Int,
        successCount: Int,
        queuedCount: Int
    ): String? {
        if (failedCount <= 0) return null

        return when {
            successCount == 0 && queuedCount == 0 -> {
                if (isGroupExport) {
                    "Failed to export calls to Timesmith"
                } else {
                    "Failed to export call to Timesmith"
                }
            }

            else -> "Failed to process $failedCount calls"
        }
    }

    private fun observeCachedMetadata() {
        metadataJob?.cancel()
        metadataJob = combine(
            timesmithRepository.observeProjects(),
            timesmithRepository.observeTags()
        ) { projects, tags ->
            projects to tags
        }.onEach { (projects, tags) ->
            val fallbackProjectId = resolveFallbackProjectId(
                projects = projects,
                representativeNumber = _uiState.value.number
            )

            _uiState.update { current ->
                val requiredTag = tags.firstOrNull {
                    it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
                }

                val validatedProjectId = current.selectedProjectId
                    ?.takeIf { selectedId -> projects.any { it.id == selectedId } }

                val validatedTagIds = current.selectedTagIds
                    .filter { selectedId ->
                        selectedId == requiredTag?.id || tags.any { it.id == selectedId }
                    }
                    .toMutableSet()

                if (requiredTag != null) {
                    validatedTagIds.add(requiredTag.id)
                }

                current.copy(
                    availableProjects = projects,
                    availableTags = ensureRequiredTagListed(tags, requiredTag),
                    selectedProjectId = validatedProjectId ?: fallbackProjectId,
                    selectedTagIds = validatedTagIds,
                    requiredTagId = requiredTag?.id
                )
            }
        }.launchIn(viewModelScope)
    }

    private suspend fun resolveFallbackProjectId(
        projects: List<TimesmithProject>,
        representativeNumber: String
    ): String? {
        val mappedProjectId = representativeNumber
            .takeIf { it.isNotBlank() }
            ?.let { matcher.resolveForNumber(it)?.projectId }

        return when {
            mappedProjectId != null && projects.any { it.id == mappedProjectId } -> mappedProjectId
            else -> settings.getDefaultProject()?.takeIf { defaultId ->
                projects.any { it.id == defaultId }
            }
        }
    }

    private fun ensureRequiredTagListed(
        tags: List<TimesmithTag>,
        requiredTag: TimesmithTag?
    ): List<TimesmithTag> {
        return if (requiredTag == null || tags.any { it.id == requiredTag.id }) {
            tags
        } else {
            listOf(requiredTag) + tags
        }
    }

    private suspend fun ensureRequiredSyncTag(
        existingTags: List<TimesmithTag>
    ): TimesmithTag {
        existingTags.firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it }

        timesmithRepository.refreshTags(force = true)

        timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it }

        val created = timesmithRepository.createTag(
            name = CALL_TRACKER_SYNC_TAG_NAME,
            color = CALL_TRACKER_SYNC_TAG_COLOR
        )

        timesmithRepository.refreshTags(force = true)
        return created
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
        val identity = formatTimeEntryIdentity(
            mode = settings.getTimeEntryTitleMode(),
            displayName = displayName,
            number = number
        )

        return when {
            isGroupExport && !identity.isNullOrBlank() -> "Calls - $identity"
            isGroupExport -> "Calls"
            !identity.isNullOrBlank() -> "Call - $identity"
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

    private fun ExportCallItem.toDomainCallLogEntry(): CallLogEntry {
        return CallLogEntry(
            id = callLogId,
            number = number,
            displayName = displayName.ifBlank { null },
            type = CallLog.Calls.OUTGOING_TYPE,
            dateMillis = dateMillis,
            durationSeconds = durationSeconds
        )
    }

    private data class ExportCallItem(
        val callLogId: String,
        val number: String,
        val displayName: String,
        val dateMillis: Long,
        val durationSeconds: Long
    )
}