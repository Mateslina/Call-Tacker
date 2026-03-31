package cz.cvut.fit.calltracker.features.timetracking

import android.telephony.TelephonyManager
import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.settings.domain.TimeTrackingSettings
import cz.cvut.fit.calltracker.features.settings.domain.formatTimeEntryIdentity
import cz.cvut.fit.calltracker.features.timetracking.calllog.CallLogResolver
import cz.cvut.fit.calltracker.features.timetracking.calllog.ResolvedCallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitor
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitorEvent
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore.CallEntryContext
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore.LastCallContext
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_COLOR
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.cvut.fit.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
import cz.cvut.fit.calltracker.features.timetracking.model.CallAssignmentProfile
import cz.cvut.fit.calltracker.features.timetracking.model.PausedTimerSnapshot
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import retrofit2.HttpException

@Singleton
class CallTimeTrackingCoordinator @Inject constructor(
    private val callMonitor: CallMonitor,
    private val timesmithRepository: TimesmithRepository,
    private val store: CallTimeTrackingStore,
    private val callLogResolver: CallLogResolver,
    private val matcher: PhoneNumberProjectMatcher,
    private val settings: TimeTrackingSettings,
    private val contactsRepository: ContactsRepository,
    private val exportedCallsStore: ExportedCallsStore
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true

        Log.d(TAG, "CallTimeTrackingCoordinator started")

        scope.launch {
            callMonitor.events.collectLatest { event ->
                when (event) {
                    is CallMonitorEvent.CallStarted -> handleCallStarted(event)
                    is CallMonitorEvent.CallEnded -> handleCallEnded(event)
                }
            }
        }
    }

    fun reconcileStateAfterMonitorStart() {
        scope.launch {
            val monitorState = callMonitor.state.value
            val activeSession = store.getActiveCallSession()

            Log.d(
                TAG,
                "Reconciling tracking state after monitor start: " +
                        "telephonyState=${monitorState.telephonyState}, " +
                        "isCallOngoing=${monitorState.isCallOngoing}, " +
                        "activeSession=${activeSession?.timesmithEntryId}, " +
                        "lastKnownPhoneNumber=${monitorState.lastKnownPhoneNumber}"
            )

            if (monitorState.isCallOngoing) {
                if (activeSession == null) {
                    Log.d(TAG, "Recovery: ongoing call detected without active session, recreating tracking")
                    handleCallStarted(
                        CallMonitorEvent.CallStarted(
                            startedAtMillis = monitorState.lastCallStartedAtMillis
                                ?: System.currentTimeMillis(),
                            number = monitorState.lastKnownPhoneNumber
                        )
                    )
                    return@launch
                }

                val currentTimer = runCatching {
                    timesmithRepository.getCurrentTimer()
                }.getOrNull()

                if (currentTimer == null) {
                    Log.w(
                        TAG,
                        "Recovery: active session exists but remote timer is missing during ongoing call, recreating"
                    )
                    store.clearActiveCallSession()

                    handleCallStarted(
                        CallMonitorEvent.CallStarted(
                            startedAtMillis = activeSession.startedAtMillis,
                            number = activeSession.number ?: monitorState.lastKnownPhoneNumber
                        )
                    )
                } else {
                    Log.d(TAG, "Recovery: active session and remote timer are consistent")
                }

                return@launch
            }

            if (
                !monitorState.isCallOngoing &&
                activeSession != null &&
                monitorState.telephonyState == TelephonyManager.CALL_STATE_IDLE
            ) {
                Log.d(
                    TAG,
                    "Recovery: stale active session found while telephony is idle, finalizing previous call"
                )

                handleCallEnded(
                    CallMonitorEvent.CallEnded(
                        endedAtMillis = monitorState.lastCallEndedAtMillis
                            ?: System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun handleCallStarted(event: CallMonitorEvent.CallStarted) {
        Log.d(TAG, "handleCallStarted: startedAtMillis=${event.startedAtMillis}, number=${event.number}")

        if (!timesmithRepository.isLoggedIn()) {
            Log.d(TAG, "Skipping call tracking start: user not logged in to Timesmith")
            return
        }

        if (store.getActiveCallSession() != null) {
            Log.d(TAG, "Skipping call tracking start: active call session already exists")
            return
        }

        val currentTimer = try {
            timesmithRepository.getCurrentTimer()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read current timer before call start", t)
            return
        }

        if (currentTimer != null) {
            Log.d(
                TAG,
                "Existing remote timer found before call start: id=${currentTimer.id}, description=${currentTimer.description}, projectId=${currentTimer.projectId}, tagIds=${currentTimer.safeTagIds}"
            )

            store.savePausedTimer(
                PausedTimerSnapshot(
                    description = currentTimer.description.orEmpty(),
                    billable = currentTimer.billable,
                    projectId = currentTimer.projectId,
                    tagIds = currentTimer.safeTagIds
                )
            )

            try {
                timesmithRepository.stopCurrentTimer()
                Log.d(TAG, "Existing remote timer stopped before call timer start")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to stop existing remote timer before call timer start", t)
                store.clearPausedTimer()
                return
            }

            val stillRunning = try {
                timesmithRepository.getCurrentTimer()
            } catch (t: Throwable) {
                Log.w(
                    TAG,
                    "Failed to verify remote timer stop before call timer start, continuing optimistically",
                    t
                )
                null
            }

            if (stillRunning != null) {
                Log.w(TAG, "Remote timer still running after stop attempt, aborting call timer start")
                return
            }

            Log.d(TAG, "Remote timer stop verified or treated as stopped")
        } else {
            Log.d(TAG, "No existing remote timer found before call start")
            store.clearPausedTimer()
        }

        val startNumber = event.number
        val resolvedMapping = matcher.resolveForNumber(startNumber)

        val requiredSyncTagId = try {
            ensureRequiredSyncTagId()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to ensure required CallTracker tag before automatic call start", t)
            return
        }

        val assignment = CallAssignmentProfile(
            projectId = resolvedMapping?.projectId ?: settings.getDefaultProject(),
            tagIds = ensureRequiredSyncTagId(
                tagIds = resolvedMapping?.tagIds ?: settings.getDefaultTags(),
                requiredSyncTagId = requiredSyncTagId
            ),
            billable = resolvedMapping?.billable ?: settings.isDefaultBillable()
        )

        val initialDisplayName = resolveDisplayNameForNumber(startNumber)
        val description = buildDescription(
            displayName = initialDisplayName,
            number = startNumber
        )

        Log.d(
            TAG,
            "Starting remote call timer: description=$description, projectId=${assignment.projectId}, tagIds=${assignment.tagIds}, billable=${assignment.billable}, matchedFromNumber=$startNumber"
        )

        val callTimer = tryStartCallTimerWithRecovery(
            request = StartTimesmithTimerRequest(
                description = description,
                billable = assignment.billable,
                projectId = assignment.projectId,
                tagIds = assignment.safeTagIds
            )
        )

        if (callTimer == null) {
            Log.e(TAG, "Call timer could not be started")
            return
        }

        val savedProjectId = callTimer.projectId ?: assignment.projectId
        val savedTagIds = ensureRequiredSyncTagId(
            tagIds = if (callTimer.safeTagIds.isNotEmpty()) {
                callTimer.safeTagIds
            } else {
                assignment.safeTagIds
            },
            requiredSyncTagId = requiredSyncTagId
        )
        val savedBillable = callTimer.billable

        store.saveActiveCallSession(
            ActiveCallTimeTrackingSession(
                timesmithEntryId = callTimer.id,
                startedAtMillis = event.startedAtMillis,
                projectId = savedProjectId,
                tagIds = savedTagIds,
                billable = savedBillable,
                number = startNumber,
                contactLookupKey = resolvedMapping?.contactLookupKey
            )
        )

        Log.d(
            TAG,
            "Active call session saved: entryId=${callTimer.id}, projectId=$savedProjectId, tagIds=$savedTagIds, billable=$savedBillable"
        )
    }

    private suspend fun handleCallEnded(event: CallMonitorEvent.CallEnded) {
        Log.d(TAG, "handleCallEnded: endedAtMillis=${event.endedAtMillis}")

        if (!timesmithRepository.isLoggedIn()) {
            Log.d(TAG, "Skipping call tracking end: user not logged in to Timesmith")
            store.clearActiveCallSession()
            store.clearPausedTimer()
            return
        }

        val activeCallSession = store.getActiveCallSession()
        if (activeCallSession == null) {
            Log.d(TAG, "Skipping call tracking end: no active call session")

            val pausedTimer = store.getPausedTimer()
            if (pausedTimer != null) {
                Log.d(TAG, "No active call session, but paused timer exists. Trying restore.")
                restorePausedTimer(pausedTimer)
                store.clearPausedTimer()
            }

            return
        }

        val stopped = try {
            timesmithRepository.stopCurrentTimer()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to stop remote call timer on call end", t)
            null
        }

        val refreshedStopped = refreshStoppedEntryWithRetry(
            entryId = stopped?.id ?: activeCallSession.timesmithEntryId
        )

        Log.d(
            TAG,
            "Stopped call entry state: stopResponse=${entrySummary(stopped)}, refreshed=${entrySummary(refreshedStopped)}"
        )

        val expectedResolvedDurationSeconds = resolveDurationSeconds(refreshedStopped ?: stopped)

        val callLog = resolveCompletedCallLogWithRetry(
            startedAtMillis = activeCallSession.startedAtMillis,
            endedAtMillis = event.endedAtMillis,
            expectedNumber = activeCallSession.number,
            expectedDurationSeconds = expectedResolvedDurationSeconds
        )

        val finalNumber = callLog?.number ?: activeCallSession.number
        val finalNormalizedNumber = PhoneNumberNormalizer.normalize(finalNumber)
        val finalContactLookupKey = tryResolveFinalLookupKey(
            finalNumber = finalNumber,
            fallbackLookupKey = activeCallSession.contactLookupKey
        )

        store.saveLastCallContext(
            LastCallContext(
                number = finalNumber,
                contactLookupKey = finalContactLookupKey
            )
        )

        val finalEntryId = refreshedStopped?.id ?: stopped?.id ?: activeCallSession.timesmithEntryId
        store.saveCallEntryContext(
            entryId = finalEntryId,
            context = CallEntryContext(
                number = finalNumber,
                contactLookupKey = finalContactLookupKey
            )
        )

        val finalProjectId = mergeProjectId(
            remotePrimary = refreshedStopped?.projectId,
            remoteFallback = stopped?.projectId,
            localFallback = activeCallSession.projectId
        )

        val requiredSyncTagId = try {
            ensureRequiredSyncTagId()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to ensure required CallTracker tag before final automatic call update", t)
            null
        }

        val finalTagIds = ensureRequiredSyncTagId(
            tagIds = mergeTagIds(
                remotePrimary = refreshedStopped?.safeTagIds,
                remoteFallback = stopped?.safeTagIds,
                localFallback = activeCallSession.tagIds
            ),
            requiredSyncTagId = requiredSyncTagId
        )

        val finalBillable =
            refreshedStopped?.billable ?: stopped?.billable ?: activeCallSession.billable
        val finalStartTime = refreshedStopped?.startTime ?: stopped?.startTime
        val finalEndTime = refreshedStopped?.endTime ?: stopped?.endTime ?: finalStartTime

        Log.d(
            TAG,
            "Final merged assignment: projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
        )

        if (refreshedStopped != null && finalStartTime != null && finalEndTime != null) {
            val finalDisplayName = callLog?.displayName ?: resolveDisplayNameForNumber(finalNumber)
            val description = buildDescription(
                displayName = finalDisplayName,
                number = finalNumber ?: activeCallSession.number
            )

            Log.d(
                TAG,
                "Updating stopped call entry: id=${refreshedStopped.id}, description=$description, projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
            )

            try {
                timesmithRepository.updateTimeEntry(
                    id = refreshedStopped.id,
                    request = UpdateTimesmithTimeEntryRequest(
                        description = description,
                        billable = finalBillable,
                        startTime = finalStartTime,
                        endTime = finalEndTime,
                        projectId = finalProjectId,
                        tagIds = finalTagIds
                    )
                )

                matcher.saveMappingForContext(
                    normalizedNumber = finalNormalizedNumber,
                    contactLookupKey = finalContactLookupKey,
                    projectId = finalProjectId,
                    tagIds = finalTagIds,
                    billable = finalBillable
                )

                Log.d(TAG, "Stopped call entry updated and mapping saved from merged state")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to update stopped call entry or save mapping", t)
            }
        } else {
            Log.d(
                TAG,
                "Skipping final update. refreshedStopped=${refreshedStopped != null}, finalStartTime=$finalStartTime, finalEndTime=$finalEndTime"
            )

            try {
                matcher.saveMappingForContext(
                    normalizedNumber = finalNormalizedNumber,
                    contactLookupKey = finalContactLookupKey,
                    projectId = finalProjectId,
                    tagIds = finalTagIds,
                    billable = finalBillable
                )
                Log.d(TAG, "Mapping saved from merged state without final description update")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to save mapping without final description update", t)
            }
        }

        markAutomaticCallAsExported(
            callLog = callLog,
            stopped = stopped,
            refreshedStopped = refreshedStopped,
            fallbackEntryId = activeCallSession.timesmithEntryId
        )

        val pausedTimer = store.getPausedTimer()
        if (pausedTimer != null) {
            restorePausedTimer(pausedTimer)
        } else {
            Log.d(TAG, "No paused timer to restore after call end")
        }

        store.clearActiveCallSession()
        store.clearPausedTimer()

        Log.d(TAG, "Call tracking session cleared")
    }

    private suspend fun resolveCompletedCallLogWithRetry(
        startedAtMillis: Long,
        endedAtMillis: Long,
        expectedNumber: String?,
        expectedDurationSeconds: Long?
    ): ResolvedCallLogEntry? {
        var bestCandidate: ResolvedCallLogEntry? = null
        var bestScore = Long.MAX_VALUE

        repeat(CALL_LOG_RESOLUTION_ATTEMPTS) { attempt ->
            if (attempt > 0) {
                delay(CALL_LOG_RESOLUTION_RETRY_DELAY_MS)
            }

            val candidate = try {
                callLogResolver.resolveLastCall(
                    afterMillis = startedAtMillis - CALL_LOG_LOOKBACK_MILLIS
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to resolve final call log entry on attempt=${attempt + 1}", t)
                null
            }

            if (candidate == null) {
                return@repeat
            }

            val score = calculateResolvedCallLogScore(
                candidate = candidate,
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                expectedNumber = expectedNumber,
                expectedDurationSeconds = expectedDurationSeconds
            ) ?: return@repeat

            if (score < bestScore) {
                bestCandidate = candidate
                bestScore = score
            }

            if (score <= PERFECT_CALL_LOG_MATCH_SCORE) {
                return bestCandidate
            }
        }

        if (bestCandidate == null) {
            Log.d(TAG, "Final call log entry could not be resolved after retries")
        } else {
            Log.d(TAG, "Resolved final call log entry after retries: id=${bestCandidate?.id}, startAtMillis=${bestCandidate?.startAtMillis}, durationSeconds=${bestCandidate?.durationSeconds}")
        }

        return bestCandidate
    }

    private fun calculateResolvedCallLogScore(
        candidate: ResolvedCallLogEntry,
        startedAtMillis: Long,
        endedAtMillis: Long,
        expectedNumber: String?,
        expectedDurationSeconds: Long?
    ): Long? {
        val startDiff = abs(candidate.startAtMillis - startedAtMillis)
        if (startDiff > CALL_LOG_START_TOLERANCE_MILLIS) {
            return null
        }

        val candidateDurationSeconds = candidate.durationSeconds
        val effectiveExpectedDurationSeconds = expectedDurationSeconds
            ?: ((endedAtMillis - startedAtMillis).coerceAtLeast(0L) / 1000L)

        val durationDiff = abs(candidateDurationSeconds - effectiveExpectedDurationSeconds)
        if (durationDiff > CALL_LOG_DURATION_TOLERANCE_SECONDS) {
            return null
        }

        val expectedNormalizedNumber = PhoneNumberNormalizer.normalize(expectedNumber)
        val candidateNormalizedNumber = PhoneNumberNormalizer.normalize(candidate.number)
        val numberMismatchPenalty = if (
            expectedNormalizedNumber != null &&
            candidateNormalizedNumber != null &&
            expectedNormalizedNumber != candidateNormalizedNumber
        ) {
            return null
        } else {
            0L
        }

        return startDiff + (durationDiff * 1_000L) + numberMismatchPenalty
    }

    private fun resolveDurationSeconds(entry: TimesmithTimeEntry?): Long? {
        val safeEntry = entry ?: return null
        safeEntry.duration?.let { duration ->
            if (duration >= 0L) return duration
        }

        val startMillis = safeEntry.startTime
            ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return null
        val endMillis = safeEntry.endTime
            ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return null

        if (endMillis < startMillis) {
            return null
        }

        return (endMillis - startMillis) / 1000L
    }

    private suspend fun refreshStoppedEntryWithRetry(entryId: String?): TimesmithTimeEntry? {
        val safeEntryId = entryId ?: return null

        var latest: TimesmithTimeEntry? = null

        repeat(4) { attempt ->
            if (attempt > 0) {
                delay(300)
            }

            latest = try {
                timesmithRepository.getTimeEntry(safeEntryId)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to refresh stopped entry on attempt=${attempt + 1}", t)
                latest
            }
        }

        return latest
    }

    private suspend fun restorePausedTimer(pausedTimer: PausedTimerSnapshot) {
        val restoredTagIds = pausedTimer.tagIds.filter { it.isNotBlank() }

        Log.d(
            TAG,
            "Restoring previously paused remote timer: description=${pausedTimer.description}, projectId=${pausedTimer.projectId}, tagIds=$restoredTagIds, billable=${pausedTimer.billable}"
        )

        try {
            timesmithRepository.startTimer(
                StartTimesmithTimerRequest(
                    description = pausedTimer.description,
                    billable = pausedTimer.billable,
                    projectId = pausedTimer.projectId,
                    tagIds = restoredTagIds
                )
            )
            Log.d(TAG, "Previously paused remote timer restored")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to restore previously paused remote timer", t)
        }
    }

    private suspend fun tryResolveFinalLookupKey(
        finalNumber: String?,
        fallbackLookupKey: String?
    ): String? {
        val resolved = try {
            matcher.resolveForNumber(finalNumber)?.contactLookupKey
        } catch (_: Throwable) {
            null
        }

        return resolved ?: fallbackLookupKey
    }

    private suspend fun tryStartCallTimerWithRecovery(
        request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry? {
        return try {
            val started = timesmithRepository.startTimer(request)
            Log.d(TAG, "Remote call timer started successfully: ${entrySummary(started)}")
            started
        } catch (e: HttpException) {
            if (e.code() != 409) {
                Log.e(TAG, "Failed to start remote call timer", e)
                return null
            }

            Log.w(TAG, "Timesmith reported running timer (409), trying one recovery stop/start cycle")

            try {
                timesmithRepository.stopCurrentTimer()
                delay(500)
                val restarted = timesmithRepository.startTimer(request)
                Log.d(TAG, "Remote call timer started after recovery: ${entrySummary(restarted)}")
                restarted
            } catch (t: Throwable) {
                Log.e(TAG, "Recovery stop/start cycle failed", t)
                null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start remote call timer", t)
            null
        }
    }

    private suspend fun ensureRequiredSyncTagId(): String {
        timesmithRepository.refreshTags(force = false)

        timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it.id }

        timesmithRepository.refreshTags(force = true)

        timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it.id }

        val created = timesmithRepository.createTag(
            name = CALL_TRACKER_SYNC_TAG_NAME,
            color = CALL_TRACKER_SYNC_TAG_COLOR
        )

        timesmithRepository.refreshTags(force = true)
        return created.id
    }

    private fun ensureRequiredSyncTagId(
        tagIds: List<String>,
        requiredSyncTagId: String?
    ): List<String> {
        val cleaned = tagIds.filter { it.isNotBlank() }.distinct().toMutableList()

        if (!requiredSyncTagId.isNullOrBlank() && requiredSyncTagId !in cleaned) {
            cleaned.add(requiredSyncTagId)
        }

        return cleaned
    }

    private fun mergeProjectId(
        remotePrimary: String?,
        remoteFallback: String?,
        localFallback: String?
    ): String? {
        return remotePrimary ?: remoteFallback ?: localFallback
    }

    private fun mergeTagIds(
        remotePrimary: List<String>?,
        remoteFallback: List<String>?,
        localFallback: List<String>?
    ): List<String> {
        val primary = remotePrimary.orEmpty().filter { it.isNotBlank() }
        if (primary.isNotEmpty()) return primary.distinct()

        val fallback = remoteFallback.orEmpty().filter { it.isNotBlank() }
        if (fallback.isNotEmpty()) return fallback.distinct()

        return localFallback.orEmpty().filter { it.isNotBlank() }.distinct()
    }

    private suspend fun resolveDisplayNameForNumber(number: String?): String? {
        val safeNumber = number?.trim().orEmpty()
        if (safeNumber.isBlank()) return null

        return try {
            contactsRepository.getByPhoneNumber(safeNumber)
                ?.displayName
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun buildDescription(
        displayName: String?,
        number: String?
    ): String {
        val identity = formatTimeEntryIdentity(
            mode = settings.getTimeEntryTitleMode(),
            displayName = displayName,
            number = number
        )

        return if (identity.isNullOrBlank()) {
            "Call"
        } else {
            "Call - $identity"
        }
    }

    private fun markAutomaticCallAsExported(
        callLog: ResolvedCallLogEntry?,
        stopped: TimesmithTimeEntry?,
        refreshedStopped: TimesmithTimeEntry?,
        fallbackEntryId: String?
    ) {
        val callLogId = callLog?.id?.trim().orEmpty()
        if (callLogId.isBlank()) {
            Log.d(TAG, "Skipping exported state update: missing call log id")
            return
        }

        val timeEntryId = (refreshedStopped?.id ?: stopped?.id ?: fallbackEntryId).orEmpty()
        if (timeEntryId.isBlank()) {
            Log.d(TAG, "Skipping exported state update: missing time entry id")
            return
        }

        val remoteEntryExists = refreshedStopped != null || stopped != null
        if (!remoteEntryExists) {
            Log.d(TAG, "Skipping exported state update: no confirmed stopped remote entry")
            return
        }

        exportedCallsStore.markExported(callLogId, timeEntryId)
        Log.d(TAG, "Marked automatic call as exported: callLogId=$callLogId, timeEntryId=$timeEntryId")
    }

    private fun entrySummary(entry: TimesmithTimeEntry?): String {
        if (entry == null) return "null"
        return "id=${entry.id}, description=${entry.description}, projectId=${entry.projectId}, tagIds=${entry.safeTagIds}, billable=${entry.billable}, startTime=${entry.startTime}, endTime=${entry.endTime}, duration=${entry.duration}"
    }

    private companion object {

        // === Call log resolving ===
        private const val CALL_LOG_RESOLUTION_ATTEMPTS = 5
        private const val CALL_LOG_RESOLUTION_RETRY_DELAY_MS = 500L

        private const val CALL_LOG_LOOKBACK_MILLIS = 60_000L

        // === Matching ===
        private const val CALL_LOG_START_TOLERANCE_MILLIS = 15_000L
        private const val CALL_LOG_DURATION_TOLERANCE_SECONDS = 15L

        private const val PERFECT_CALL_LOG_MATCH_SCORE = 0L

        private const val TAG = "CallTimeTracking"
    }
}


