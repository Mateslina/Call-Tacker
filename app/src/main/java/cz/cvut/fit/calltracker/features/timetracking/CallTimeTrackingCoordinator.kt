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
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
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
    private val exportedCallsStore: ExportedCallsStore,
    private val callExportRepository: CallExportRepository,
    private val callAssignmentSyncer: CallAssignmentSyncer
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true

        Log.d(TAG, "CallTimeTrackingCoordinator started")

        scope.launch {
            callMonitor.events.collect { event ->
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

                if (isLocalOnlySessionId(activeSession.timesmithEntryId)) {
                    Log.d(TAG, "Recovery: local-only call session is active and waiting for call end")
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

        val startNumber = event.number

        runCatching {
            callAssignmentSyncer.syncCallTrackerMappingsFromApi(forceRefresh = true)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not sync CallTracker mappings before automatic call start, using local mapping cache",
                throwable
            )
        }

        val resolvedMapping = matcher.resolveForNumber(startNumber)
        val assignment = resolveAutomaticAssignment(resolvedMapping)
        val initialDisplayName = resolveDisplayNameForNumber(startNumber)
        val description = buildDescription(
            displayName = initialDisplayName,
            number = startNumber
        )

        val currentTimer = try {
            timesmithRepository.getCurrentTimer()
        } catch (t: Throwable) {
            if (isRetryableOfflineFailure(t)) {
                Log.w(TAG, "Current timer could not be read before call start, falling back to local-only tracking", t)
                saveLocalOnlyActiveSession(
                    event = event,
                    assignment = assignment,
                    contactLookupKey = resolvedMapping?.contactLookupKey
                )
            } else {
                Log.e(TAG, "Failed to read current timer before call start", t)
            }
            return
        }

        var shouldRestorePausedTimer = false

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
                shouldRestorePausedTimer = true
                Log.d(TAG, "Existing remote timer stopped before call timer start")
            } catch (t: Throwable) {
                if (isRetryableOfflineFailure(t)) {
                    Log.w(TAG, "Failed to stop existing remote timer before call timer start, using local-only tracking", t)
                    store.clearPausedTimer()
                    saveLocalOnlyActiveSession(
                        event = event,
                        assignment = assignment,
                        contactLookupKey = resolvedMapping?.contactLookupKey
                    )
                } else {
                    Log.e(TAG, "Failed to stop existing remote timer before call timer start", t)
                    store.clearPausedTimer()
                }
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
                store.clearPausedTimer()
                return
            }

            Log.d(TAG, "Remote timer stop verified or treated as stopped")
        } else {
            Log.d(TAG, "No existing remote timer found before call start")
            store.clearPausedTimer()
        }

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
            Log.w(TAG, "Call timer could not be started, falling back to local-only tracking")
            if (!shouldRestorePausedTimer) {
                store.clearPausedTimer()
            }
            saveLocalOnlyActiveSession(
                event = event,
                assignment = assignment,
                contactLookupKey = resolvedMapping?.contactLookupKey
            )
            return
        }

        val requiredSyncTagId = cachedRequiredSyncTagIdOrNull()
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
                contactLookupKey = resolvedMapping?.contactLookupKey,
                shouldRestorePausedTimer = shouldRestorePausedTimer
            )
        )

        Log.d(
            TAG,
            "Active call session saved: entryId=${callTimer.id}, projectId=$savedProjectId, tagIds=$savedTagIds, billable=$savedBillable, shouldRestorePausedTimer=$shouldRestorePausedTimer"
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
            Log.d(
                TAG,
                "Skipping call tracking end: no active call session. Clearing stale paused timer without restore."
            )
            store.clearPausedTimer()
            return
        }

        val localOnlySession = isLocalOnlySessionId(activeCallSession.timesmithEntryId)

        val stopped = if (localOnlySession) {
            null
        } else {
            try {
                timesmithRepository.stopCurrentTimer()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to stop remote call timer on call end", t)
                null
            }
        }

        val refreshedStopped = if (localOnlySession) {
            null
        } else {
            refreshStoppedEntryWithRetry(
                entryId = stopped?.id ?: activeCallSession.timesmithEntryId
            )
        }

        Log.d(
            TAG,
            "Stopped call entry state: stopResponse=${entrySummary(stopped)}, refreshed=${entrySummary(refreshedStopped)}, localOnly=$localOnlySession"
        )

        val expectedResolvedDurationSeconds = resolveDurationSeconds(refreshedStopped ?: stopped)

        val callLog = resolveCompletedCallLogWithRetry(
            startedAtMillis = activeCallSession.startedAtMillis,
            endedAtMillis = event.endedAtMillis,
            expectedNumber = activeCallSession.number,
            expectedDurationSeconds = expectedResolvedDurationSeconds
        ) ?: buildFallbackResolvedCallLogEntry(
            activeCallSession = activeCallSession,
            endedAtMillis = event.endedAtMillis,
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

        val finalProjectId = mergeProjectId(
            remotePrimary = refreshedStopped?.projectId,
            remoteFallback = stopped?.projectId,
            localFallback = activeCallSession.projectId
        )

        val requiredSyncTagId = getRequiredSyncTagIdForAutomaticCall()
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
        val finalDisplayName = callLog?.displayName ?: resolveDisplayNameForNumber(finalNumber)
        val finalDescription = buildDescription(
            displayName = finalDisplayName,
            number = finalNumber ?: activeCallSession.number
        )

        if (!localOnlySession) {
            val finalEntryId = refreshedStopped?.id ?: stopped?.id
            if (!finalEntryId.isNullOrBlank()) {
                store.saveCallEntryContext(
                    entryId = finalEntryId,
                    context = CallEntryContext(
                        number = finalNumber,
                        contactLookupKey = finalContactLookupKey
                    )
                )
            }
        }

        Log.d(
            TAG,
            "Final merged assignment: projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
        )

        if (!localOnlySession && refreshedStopped != null && finalStartTime != null && finalEndTime != null) {
            Log.d(
                TAG,
                "Updating stopped call entry: id=${refreshedStopped.id}, description=$finalDescription, projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
            )

            try {
                timesmithRepository.updateTimeEntry(
                    id = refreshedStopped.id,
                    request = UpdateTimesmithTimeEntryRequest(
                        description = finalDescription,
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
                "Skipping final update. refreshedStopped=${refreshedStopped != null}, finalStartTime=$finalStartTime, finalEndTime=$finalEndTime, localOnly=$localOnlySession"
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

        val hasConfirmedRemoteEntry = refreshedStopped != null || stopped != null
        if (hasConfirmedRemoteEntry) {
            markAutomaticCallAsExported(
                callLog = callLog,
                stopped = stopped,
                refreshedStopped = refreshedStopped,
                fallbackEntryId = activeCallSession.timesmithEntryId
            )
        } else {
            queueAutomaticCallForDeferredExport(
                callLog = callLog,
                description = finalDescription,
                projectId = finalProjectId,
                tagIds = finalTagIds,
                billable = finalBillable
            )
        }

        val pausedTimer = if (activeCallSession.shouldRestorePausedTimer) {
            store.getPausedTimer()
        } else {
            Log.d(TAG, "Active call session was not marked for paused timer restore")
            null
        }

        store.clearActiveCallSession()
        store.clearPausedTimer()

        if (pausedTimer != null) {
            restorePausedTimer(pausedTimer)
        } else {
            Log.d(TAG, "No paused timer to restore after call end")
        }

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

            val candidates = try {
                callLogResolver.resolveRecentCalls(
                    afterMillis = startedAtMillis - CALL_LOG_LOOKBACK_MILLIS,
                    limit = CALL_LOG_RESOLUTION_CANDIDATE_LIMIT
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to resolve final call log candidates on attempt=${attempt + 1}", t)
                emptyList()
            }

            candidates.forEach { candidate ->
                val score = calculateResolvedCallLogScore(
                    candidate = candidate,
                    startedAtMillis = startedAtMillis,
                    endedAtMillis = endedAtMillis,
                    expectedNumber = expectedNumber,
                    expectedDurationSeconds = expectedDurationSeconds
                ) ?: return@forEach

                if (score < bestScore) {
                    bestCandidate = candidate
                    bestScore = score
                }
            }

            if (bestScore <= PERFECT_CALL_LOG_MATCH_SCORE) {
                return bestCandidate
            }
        }

        if (bestCandidate == null) {
            Log.d(TAG, "Final call log entry could not be resolved after retries")
        } else {
            Log.d(
                TAG,
                "Resolved final call log entry after retries: id=${bestCandidate?.id}, startAtMillis=${bestCandidate?.startAtMillis}, durationSeconds=${bestCandidate?.durationSeconds}"
            )
        }

        return bestCandidate
    }

    private fun buildFallbackResolvedCallLogEntry(
        activeCallSession: ActiveCallTimeTrackingSession,
        endedAtMillis: Long,
        expectedDurationSeconds: Long?
    ): ResolvedCallLogEntry {
        val normalizedNumber = PhoneNumberNormalizer.normalize(activeCallSession.number) ?: "unknown"
        val durationSeconds = expectedDurationSeconds
            ?: ((endedAtMillis - activeCallSession.startedAtMillis).coerceAtLeast(0L) / 1000L)

        val syntheticId = buildSyntheticQueuedCallLogId(
            startedAtMillis = activeCallSession.startedAtMillis,
            normalizedNumber = normalizedNumber,
            durationSeconds = durationSeconds
        )

        Log.w(
            TAG,
            "Using fallback synthetic call log entry for offline export queue: id=$syntheticId, startAtMillis=${activeCallSession.startedAtMillis}, durationSeconds=$durationSeconds"
        )

        return ResolvedCallLogEntry(
            id = syntheticId,
            number = activeCallSession.number,
            type = android.provider.CallLog.Calls.OUTGOING_TYPE,
            startAtMillis = activeCallSession.startedAtMillis,
            durationSeconds = durationSeconds,
            displayName = null
        )
    }

    private fun buildSyntheticQueuedCallLogId(
        startedAtMillis: Long,
        normalizedNumber: String,
        durationSeconds: Long
    ): String {
        return "$SYNTHETIC_CALL_LOG_ID_PREFIX$startedAtMillis:$normalizedNumber:${durationSeconds.coerceAtLeast(0L)}"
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

    private suspend fun resolveAutomaticAssignment(
        resolvedMapping: cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberMapping?
    ): CallAssignmentProfile {
        val requiredSyncTagId = getRequiredSyncTagIdForAutomaticCall()

        return CallAssignmentProfile(
            projectId = resolvedMapping?.projectId ?: settings.getDefaultProject(),
            tagIds = ensureRequiredSyncTagId(
                tagIds = resolvedMapping?.tagIds ?: settings.getDefaultTags(),
                requiredSyncTagId = requiredSyncTagId
            ),
            billable = resolvedMapping?.billable ?: settings.isDefaultBillable()
        )
    }

    private fun saveLocalOnlyActiveSession(
        event: CallMonitorEvent.CallStarted,
        assignment: CallAssignmentProfile,
        contactLookupKey: String?
    ) {
        val localOnlySessionId = buildLocalOnlySessionId(
            startedAtMillis = event.startedAtMillis,
            number = event.number
        )

        store.saveActiveCallSession(
            ActiveCallTimeTrackingSession(
                timesmithEntryId = localOnlySessionId,
                startedAtMillis = event.startedAtMillis,
                projectId = assignment.projectId,
                tagIds = assignment.safeTagIds,
                billable = assignment.billable,
                number = event.number,
                contactLookupKey = contactLookupKey,
                shouldRestorePausedTimer = false
            )
        )

        Log.d(
            TAG,
            "Local-only active call session saved: entryId=$localOnlySessionId, projectId=${assignment.projectId}, tagIds=${assignment.safeTagIds}, billable=${assignment.billable}"
        )
    }

    private suspend fun getRequiredSyncTagIdForAutomaticCall(): String? {
        return try {
            ensureRequiredSyncTagId()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to ensure CallTracker tag right now, falling back to cached tag only", t)
            cachedRequiredSyncTagIdOrNull()
        }
    }

    private suspend fun cachedRequiredSyncTagIdOrNull(): String? {
        return timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.id
    }

    private suspend fun queueAutomaticCallForDeferredExport(
        callLog: ResolvedCallLogEntry?,
        description: String,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean
    ) {
        val safeCallLog = callLog
        if (safeCallLog == null) {
            Log.w(TAG, "Automatic offline fallback export could not be queued because the finished call log entry was not resolved")
            return
        }

        val resolvedMapping = try {
            matcher.resolveForNumber(safeCallLog.number)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to resolve mapping for queued automatic call, using provided fallback values", t)
            null
        }

        val requiredSyncTagId = getRequiredSyncTagIdForAutomaticCall()
        val resolvedProjectId = resolvedMapping?.projectId ?: projectId
        val resolvedTagIds = ensureRequiredSyncTagId(
            tagIds = resolvedMapping?.tagIds ?: tagIds,
            requiredSyncTagId = requiredSyncTagId
        )
        val resolvedBillable = resolvedMapping?.billable ?: billable

        val result = callExportRepository.exportCalls(
            calls = listOf(
                CallLogEntry(
                    id = safeCallLog.id,
                    number = safeCallLog.number.orEmpty(),
                    displayName = safeCallLog.displayName,
                    type = safeCallLog.type,
                    dateMillis = safeCallLog.startAtMillis,
                    durationSeconds = safeCallLog.durationSeconds
                )
            ),
            projectId = resolvedProjectId,
            tagIds = resolvedTagIds,
            description = description,
            billable = resolvedBillable
        )

        when {
            result.exportedCallLogIds.isNotEmpty() -> {
                Log.d(TAG, "Automatic fallback call was exported immediately after call end")
            }

            result.queuedCallLogIds.isNotEmpty() -> {
                Log.d(
                    TAG,
                    "Automatic fallback call was queued for later export after reconnect with resolvedProjectId=$resolvedProjectId, resolvedTagIds=$resolvedTagIds, resolvedBillable=$resolvedBillable"
                )
            }

            else -> {
                Log.w(TAG, "Automatic fallback call export failed and was not queued")
            }
        }
    }

    private fun isRetryableOfflineFailure(throwable: Throwable): Boolean {
        return when (throwable) {
            is java.io.IOException -> true
            is HttpException -> {
                val code = throwable.code()
                code == 408 || code == 409 || code == 429 || code >= 500
            }
            else -> false
        }
    }

    private fun isLocalOnlySessionId(value: String?): Boolean {
        return value?.startsWith(LOCAL_ONLY_SESSION_PREFIX) == true
    }

    private fun buildLocalOnlySessionId(
        startedAtMillis: Long,
        number: String?
    ): String {
        val normalizedNumber = PhoneNumberNormalizer.normalize(number) ?: "unknown"
        return "$LOCAL_ONLY_SESSION_PREFIX$startedAtMillis:$normalizedNumber"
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

    private fun calculateResolvedCallLogScore(
        candidate: ResolvedCallLogEntry,
        startedAtMillis: Long,
        endedAtMillis: Long,
        expectedNumber: String?,
        expectedDurationSeconds: Long?
    ): Long? {
        val startDiff = kotlin.math.abs(candidate.startAtMillis - startedAtMillis)
        if (startDiff > CALL_LOG_START_TOLERANCE_MILLIS) {
            return null
        }

        val candidateDurationSeconds = candidate.durationSeconds
        val effectiveExpectedDurationSeconds = expectedDurationSeconds
            ?: ((endedAtMillis - startedAtMillis).coerceAtLeast(0L) / 1000L)

        val durationDiff = kotlin.math.abs(candidateDurationSeconds - effectiveExpectedDurationSeconds)
        if (durationDiff > CALL_LOG_DURATION_TOLERANCE_SECONDS) {
            return null
        }

        val expectedNormalizedNumber = PhoneNumberNormalizer.normalize(expectedNumber)
        val candidateNormalizedNumber = PhoneNumberNormalizer.normalize(candidate.number)

        if (
            expectedNormalizedNumber != null &&
            candidateNormalizedNumber != null &&
            expectedNormalizedNumber != candidateNormalizedNumber
        ) {
            return null
        }

        return startDiff + (durationDiff * 1_000L)
    }

    private companion object {
        private const val CALL_LOG_RESOLUTION_ATTEMPTS = 12
        private const val CALL_LOG_RESOLUTION_RETRY_DELAY_MS = 1_000L
        private const val CALL_LOG_RESOLUTION_CANDIDATE_LIMIT = 12
        private const val CALL_LOG_LOOKBACK_MILLIS = 60_000L
        private const val CALL_LOG_START_TOLERANCE_MILLIS = 15_000L
        private const val CALL_LOG_DURATION_TOLERANCE_SECONDS = 15L
        private const val PERFECT_CALL_LOG_MATCH_SCORE = 0L
        private const val LOCAL_ONLY_SESSION_PREFIX = "local-only:"
        private const val SYNTHETIC_CALL_LOG_ID_PREFIX = "synthetic-call-log:"
        private const val TAG = "CallTimeTracking"
    }
}
