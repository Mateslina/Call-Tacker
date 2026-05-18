package cz.jagu.calltracker.features.timetracking

import android.provider.CallLog
import android.telephony.TelephonyManager
import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.jagu.calltracker.features.contacts.domain.ContactsRepository
import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry
import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import cz.jagu.calltracker.features.settings.domain.formatTimeEntryIdentity
import cz.jagu.calltracker.features.timetracking.calllog.CallLogResolver
import cz.jagu.calltracker.features.timetracking.calllog.ResolvedCallLogEntry
import cz.jagu.calltracker.features.timetracking.callmonitor.CallMonitor
import cz.jagu.calltracker.features.timetracking.callmonitor.CallMonitorEvent
import cz.jagu.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_COLOR
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.jagu.calltracker.features.timetracking.export.ExportedCallsStore
import cz.jagu.calltracker.features.timetracking.export.domain.CallExportRepository
import cz.jagu.calltracker.features.timetracking.integration.TimesmithTimeEntryIntegrationLinker
import cz.jagu.calltracker.features.timetracking.integration.toIntegrationAssignment
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
import cz.jagu.calltracker.features.timetracking.model.PausedTimerSnapshot
import cz.jagu.calltracker.features.timetracking.model.ResolvedCallAssignment
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
    private val callAssignmentSyncer: CallAssignmentSyncer,
    private val assignmentResolver: TimeEntryAssignmentResolver,
    private val integrationLinker: TimesmithTimeEntryIntegrationLinker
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
                    is CallMonitorEvent.IncomingRinging -> handleIncomingRinging(event)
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

    private fun handleIncomingRinging(event: CallMonitorEvent.IncomingRinging) {
        Log.d(
            TAG,
            "handleIncomingRinging: ringingAtMillis=${event.ringingAtMillis}, " +
                    "number=${event.number}, wasAlreadyInCall=${event.wasAlreadyInCall}"
        )
    }

    private suspend fun handleCallStarted(event: CallMonitorEvent.CallStarted) {
        Log.d(TAG, "handleCallStarted: startedAtMillis=${event.startedAtMillis}, number=${event.number}")

        if (!timesmithRepository.isLoggedIn()) {
            Log.d(TAG, "Skipping call tracking start: user not logged in to Timesmith")
            return
        }

        val previousActiveCallSession = store.getActiveCallSession()
        val isNestedCallStart = previousActiveCallSession != null

        if (
            isNestedCallStart &&
            event.wasIncomingAcceptedDuringActiveCall &&
            shouldIgnoreNestedStartBecauseIncomingWasRejected(event)
        ) {
            Log.d(
                TAG,
                "Ignoring nested CallStarted because the in-call incoming call was rejected or missed: " +
                        "number=${event.number}, startedAtMillis=${event.startedAtMillis}"
            )
            return
        }

        if (previousActiveCallSession != null) {
            val paused = pauseActiveCallSessionForNestedCall(previousActiveCallSession)
            if (!paused) {
                Log.w(TAG, "Skipping nested call tracking start: active call session could not be paused safely")
                return
            }
        }

        val startNumber = resolveSafeStartNumberForNewSession(
            rawNumber = event.number,
            previousActiveCallSession = previousActiveCallSession,
            isNestedCallStart = isNestedCallStart,
            wasIncomingAcceptedDuringActiveCall = event.wasIncomingAcceptedDuringActiveCall
        )

        syncLatestMappingForCallStartBestEffort(startNumber)

        val requiredSyncTagId = getRequiredSyncTagIdForAutomaticCall()
        val resolvedMapping = matcher.resolveForNumber(startNumber)

        val assignment = assignmentResolver.resolveFromMappingOrDefaults(
            mapping = resolvedMapping,
            requiredSyncTagId = requiredSyncTagId
        )

        val initialDisplayName = resolveDisplayNameForNumber(startNumber)
        val description = buildDescription(
            displayName = initialDisplayName,
            number = startNumber
        )

        val currentTimer = if (isNestedCallStart) {
            /*
             * For a nested call we have already stopped and stored the previously active
             * call in pauseActiveCallSessionForNestedCall(). Do not inspect Timesmith's
             * current timer again here. The API can still briefly expose the just-stopped
             * first call, and treating that as a normal pre-existing timer causes the
             * second call to inherit/restore the first call's parameters.
             */
            Log.d(TAG, "Nested call start: skipping current Timesmith timer snapshot because active call was already stored as held")
            null
        } else {
            try {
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
        }

        var shouldRestorePausedTimer = false

        if (currentTimer != null) {
            Log.d(
                TAG,
                "Existing remote timer found before call start: id=${currentTimer.id}, description=${currentTimer.description}, projectId=${currentTimer.projectId}, tagIds=${currentTimer.safeTagIds}"
            )

            val pausedIntegrationAssignments = assignmentResolver.resolveForSelectedAssignment(
                projectId = currentTimer.projectId,
                tagIds = currentTimer.safeTagIds,
                billable = currentTimer.billable
            ).safeIntegrationAssignments

            store.saveExternalPausedTimer(
                PausedTimerSnapshot(
                    description = currentTimer.description.orEmpty(),
                    billable = currentTimer.billable,
                    projectId = currentTimer.projectId,
                    tagIds = currentTimer.safeTagIds,
                    integrationAssignments = pausedIntegrationAssignments,
                    isCallSession = false
                )
            )

            try {
                timesmithRepository.stopCurrentTimer()
                shouldRestorePausedTimer = true
                Log.d(TAG, "Existing remote timer stopped before call timer start")
            } catch (t: Throwable) {
                if (isRetryableOfflineFailure(t)) {
                    Log.w(TAG, "Failed to stop existing remote timer before call timer start, using local-only tracking", t)
                    if (!isNestedCallStart) {
                        store.clearPausedTimer()
                    }
                    saveLocalOnlyActiveSession(
                        event = event,
                        assignment = assignment,
                        contactLookupKey = resolvedMapping?.contactLookupKey
                    )
                } else {
                    Log.e(TAG, "Failed to stop existing remote timer before call timer start", t)
                    if (!isNestedCallStart) {
                        store.clearPausedTimer()
                    }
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
                if (!isNestedCallStart) {
                    store.clearPausedTimer()
                }
                return
            }

            Log.d(TAG, "Remote timer stop verified or treated as stopped")
        } else {
            Log.d(TAG, "No existing remote timer found before call start")
            if (!isNestedCallStart) {
                store.clearPausedTimer()
            }
        }

        Log.d(
            TAG,
            "Starting remote call timer: description=$description, projectId=${assignment.projectId}, tagIds=${assignment.safeTagIds}, billable=${assignment.billable}, integrationAssignments=${assignment.safeIntegrationAssignments.size}, matchedFromNumber=$startNumber"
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
            if (!shouldRestorePausedTimer && !isNestedCallStart) {
                store.clearPausedTimer()
            }
            saveLocalOnlyActiveSession(
                event = event,
                assignment = assignment,
                contactLookupKey = resolvedMapping?.contactLookupKey
            )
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

        val savedIntegrationAssignments = assignmentResolver.resolveForSelectedAssignment(
            projectId = savedProjectId,
            tagIds = savedTagIds,
            billable = savedBillable,
            explicitIntegrationAssignments = assignment.safeIntegrationAssignments,
            requiredSyncTagId = requiredSyncTagId,
            suppressIntegrationAutoMapping = assignment.suppressIntegrationAutoMapping
        ).safeIntegrationAssignments

        linkIntegrationsBestEffort(
            entryId = callTimer.id,
            assignments = savedIntegrationAssignments,
            context = "after automatic call timer start"
        )

        store.saveActiveCallSession(
            ActiveCallTimeTrackingSession(
                timesmithEntryId = callTimer.id,
                startedAtMillis = event.startedAtMillis,
                projectId = savedProjectId,
                tagIds = savedTagIds,
                billable = savedBillable,
                number = startNumber,
                contactLookupKey = resolvedMapping?.contactLookupKey,
                shouldRestorePausedTimer = shouldRestorePausedTimer || store.hasPausedTimers(),
                integrationAssignments = savedIntegrationAssignments,
                suppressIntegrationAutoMapping = assignment.suppressIntegrationAutoMapping
            )
        )

        Log.d(
            TAG,
            "Active call session saved: entryId=${callTimer.id}, projectId=$savedProjectId, tagIds=$savedTagIds, billable=$savedBillable, integrationAssignments=${savedIntegrationAssignments.size}, shouldRestorePausedTimer=${shouldRestorePausedTimer || store.hasPausedTimers()}"
        )

        if (isNestedCallStart) {
            startNestedCallLogWatcher(
                sessionEntryId = callTimer.id,
                startedAtMillis = event.startedAtMillis,
                number = startNumber
            )
        }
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

        val firstRefreshedStopped = if (localOnlySession) {
            null
        } else {
            refreshStoppedEntryWithRetry(
                entryId = stopped?.id ?: activeCallSession.timesmithEntryId
            )
        }

        Log.d(
            TAG,
            "Stopped call entry state: " +
                    "stopResponse=${entrySummary(stopped)}, " +
                    "firstRefreshed=${entrySummary(firstRefreshedStopped)}, " +
                    "localOnly=$localOnlySession"
        )

        val expectedResolvedDurationSeconds = resolveDurationSeconds(firstRefreshedStopped ?: stopped)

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
            CallTimeTrackingStore.LastCallContext(
                number = finalNumber,
                contactLookupKey = finalContactLookupKey
            )
        )

        /*
         * Important:
         * Do NOT sync latest phone mapping here.
         *
         * At this point the Timesmith entry already exists and the user may have edited it
         * manually during the active call. Finalization must not overwrite that manual edit
         * with an older cached phone-number mapping.
         */
        Log.d(
            TAG,
            "Skipping latest mapping sync before final update. " +
                    "Final update uses current stopped entry state and cached mapping only."
        )

        val finalRefreshedStopped = if (localOnlySession) {
            null
        } else {
            refreshStoppedEntryWithRetry(
                entryId = firstRefreshedStopped?.id ?: stopped?.id ?: activeCallSession.timesmithEntryId
            )
        }

        val effectiveStopped = finalRefreshedStopped ?: firstRefreshedStopped ?: stopped

        Log.d(
            TAG,
            "Final stopped call entry state: " +
                    "finalRefreshed=${entrySummary(finalRefreshedStopped)}, " +
                    "effectiveRefreshed=${entrySummary(effectiveStopped)}"
        )

        val requiredSyncTagId = getRequiredSyncTagIdForAutomaticCall()
        val latestCachedMapping = matcher.resolveForNumber(finalNumber)

        /*
         * Current Timesmith entry is the source of truth after the timer exists.
         *
         * This preserves manual user edits made in Timesmith during the call:
         * - normal Timesmith project change
         * - tag change
         * - billable change
         * - removed integration link
         * - project integration link
         * - issue integration link
         */
        val shouldApplyMappingResolvedFromFinalNumber =
            activeCallSession.number.isNullOrBlank() &&
                    !finalNumber.isNullOrBlank() &&
                    latestCachedMapping != null

        if (shouldApplyMappingResolvedFromFinalNumber) {
            Log.d(
                TAG,
                "Active nested call was started without a reliable number. " +
                        "Applying mapping resolved from final call log number: " +
                        "number=$finalNumber, projectId=${latestCachedMapping?.projectId}, " +
                        "tagIds=${latestCachedMapping?.tagIds}, " +
                        "billable=${latestCachedMapping?.billable}"
            )
        }

        val baseProjectId = when {
            shouldApplyMappingResolvedFromFinalNumber -> latestCachedMapping?.projectId
            effectiveStopped != null -> effectiveStopped.projectId
            else -> latestCachedMapping?.projectId ?: activeCallSession.projectId
        }

        val baseTagIds = ensureRequiredSyncTagId(
            tagIds = when {
                shouldApplyMappingResolvedFromFinalNumber -> latestCachedMapping?.tagIds.orEmpty()
                effectiveStopped != null -> effectiveStopped.safeTagIds
                else -> latestCachedMapping?.tagIds ?: activeCallSession.tagIds
            },
            requiredSyncTagId = requiredSyncTagId
        )

        val baseBillable = when {
            shouldApplyMappingResolvedFromFinalNumber -> latestCachedMapping?.billable ?: activeCallSession.billable
            effectiveStopped != null -> effectiveStopped.billable
            else -> latestCachedMapping?.billable ?: activeCallSession.billable
        }

        val stoppedEntryIntegrationAssignments = resolveIntegrationAssignmentsFromEntryLinks(
            entry = effectiveStopped,
            context = "refreshed stopped call entry before final assignment"
        )

        val stoppedEntryLinkStateKnown = effectiveStopped != null
        val stoppedEntrySaysNoIntegrationLinks =
            stoppedEntryLinkStateKnown && stoppedEntryIntegrationAssignments.isEmpty()

        if (stoppedEntryIntegrationAssignments.isNotEmpty()) {
            matcher.rememberLastIntegrationAssignmentsForContext(
                normalizedNumber = finalNormalizedNumber,
                contactLookupKey = finalContactLookupKey,
                assignments = stoppedEntryIntegrationAssignments
            )
        }

        val suppressIntegrationAutoMapping = when {
            shouldApplyMappingResolvedFromFinalNumber &&
                    latestCachedMapping?.integrationAssignments?.isNotEmpty() == true -> false
            shouldApplyMappingResolvedFromFinalNumber -> latestCachedMapping?.suppressIntegrationAutoMapping == true
            stoppedEntrySaysNoIntegrationLinks -> true
            stoppedEntryIntegrationAssignments.isNotEmpty() -> false
            latestCachedMapping?.suppressIntegrationAutoMapping == true -> true
            activeCallSession.suppressIntegrationAutoMapping -> true
            else -> false
        }

        val explicitIntegrationAssignments = when {
            suppressIntegrationAutoMapping -> emptyList()

            stoppedEntryIntegrationAssignments.isNotEmpty() -> {
                stoppedEntryIntegrationAssignments
            }

            shouldApplyMappingResolvedFromFinalNumber &&
                    latestCachedMapping?.integrationAssignments?.isNotEmpty() == true -> {
                latestCachedMapping.integrationAssignments
            }

            /*
             * Only use cached mapping links if we do not have a current stopped entry.
             * If we have the stopped entry, it is the source of truth, except when the
             * nested call had no reliable number at start and therefore intentionally
             * started with fallback values.
             */
            effectiveStopped == null && latestCachedMapping?.integrationAssignments?.isNotEmpty() == true -> {
                latestCachedMapping.integrationAssignments
            }

            effectiveStopped == null -> {
                activeCallSession.safeIntegrationAssignments
            }

            else -> emptyList()
        }

        val finalAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = baseProjectId,
            tagIds = baseTagIds,
            billable = baseBillable,
            explicitIntegrationAssignments = explicitIntegrationAssignments,
            requiredSyncTagId = requiredSyncTagId,
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )

        val finalProjectId = finalAssignment.projectId
        val finalTagIds = finalAssignment.safeTagIds
        val finalBillable = finalAssignment.billable
        val finalIntegrationAssignments = finalAssignment.safeIntegrationAssignments

        val finalStartMillis = callLog?.startAtMillis
            ?.takeIf { it > 0L }
            ?: activeCallSession.startedAtMillis
        val finalStartTime = Instant.ofEpochMilli(finalStartMillis).toString()
        val finalEndTime = callLog
            ?.durationSeconds
            ?.takeIf { it >= 0L }
            ?.let { durationSeconds ->
                Instant.ofEpochMilli(finalStartMillis + (durationSeconds * 1_000L)).toString()
            }
            ?: effectiveStopped?.endTime
            ?: stopped?.endTime
            ?: finalStartTime
        val finalDisplayName = callLog?.displayName ?: resolveDisplayNameForNumber(finalNumber)
        val finalDescription = buildDescription(
            displayName = finalDisplayName,
            number = finalNumber ?: activeCallSession.number
        )

        if (!localOnlySession) {
            val finalEntryId = effectiveStopped?.id ?: stopped?.id
            if (!finalEntryId.isNullOrBlank()) {
                store.saveCallEntryContext(
                    entryId = finalEntryId,
                    context = CallTimeTrackingStore.CallEntryContext(
                        number = finalNumber,
                        contactLookupKey = finalContactLookupKey
                    )
                )
            }
        }

        Log.d(
            TAG,
            "Final merged assignment: projectId=$finalProjectId, " +
                    "tagIds=$finalTagIds, " +
                    "billable=$finalBillable, " +
                    "suppressIntegrationAutoMapping=${finalAssignment.suppressIntegrationAutoMapping}, " +
                    "integrationAssignments=${finalIntegrationAssignments.joinToString { assignment ->
                        "${assignment.normalizedLinkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                    }}"
        )

        if (!localOnlySession && effectiveStopped != null && finalStartTime != null && finalEndTime != null) {
            Log.d(
                TAG,
                "Updating stopped call entry: id=${effectiveStopped.id}, " +
                        "description=$finalDescription, " +
                        "projectId=$finalProjectId, " +
                        "tagIds=$finalTagIds, " +
                        "billable=$finalBillable, " +
                        "suppressIntegrationAutoMapping=${finalAssignment.suppressIntegrationAutoMapping}, " +
                        "integrationAssignments=${finalIntegrationAssignments.joinToString { assignment ->
                            "${assignment.normalizedLinkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                        }}"
            )

            try {
                val updatedEntry = timesmithRepository.updateTimeEntry(
                    id = effectiveStopped.id,
                    request = UpdateTimesmithTimeEntryRequest(
                        description = finalDescription,
                        billable = finalBillable,
                        startTime = finalStartTime,
                        endTime = finalEndTime,
                        projectId = finalProjectId,
                        tagIds = finalTagIds
                    )
                )

                linkIntegrationsBestEffort(
                    entryId = updatedEntry.id,
                    assignments = finalIntegrationAssignments,
                    context = "after stopped call entry update"
                )

                matcher.saveMappingForContext(
                    normalizedNumber = finalNormalizedNumber,
                    contactLookupKey = finalContactLookupKey,
                    projectId = finalProjectId,
                    tagIds = finalTagIds,
                    billable = finalBillable,
                    integrationAssignments = finalIntegrationAssignments,
                    suppressIntegrationAutoMapping = finalAssignment.suppressIntegrationAutoMapping
                )

                Log.d(TAG, "Stopped call entry updated and mapping saved from current stopped entry state")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to update stopped call entry or save mapping", t)
            }
        } else {
            Log.d(
                TAG,
                "Skipping final update. effectiveStopped=${effectiveStopped != null}, " +
                        "finalStartTime=$finalStartTime, finalEndTime=$finalEndTime, localOnly=$localOnlySession"
            )

            try {
                val linkEntryId = effectiveStopped?.id ?: stopped?.id
                if (!localOnlySession && !linkEntryId.isNullOrBlank()) {
                    linkIntegrationsBestEffort(
                        entryId = linkEntryId,
                        assignments = finalIntegrationAssignments,
                        context = "without final description update"
                    )
                }

                matcher.saveMappingForContext(
                    normalizedNumber = finalNormalizedNumber,
                    contactLookupKey = finalContactLookupKey,
                    projectId = finalProjectId,
                    tagIds = finalTagIds,
                    billable = finalBillable,
                    integrationAssignments = finalIntegrationAssignments,
                    suppressIntegrationAutoMapping = finalAssignment.suppressIntegrationAutoMapping
                )

                Log.d(TAG, "Mapping saved from current stopped entry state without final description update")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to save mapping without final description update", t)
            }
        }

        val hasConfirmedRemoteEntry = effectiveStopped != null || stopped != null
        if (hasConfirmedRemoteEntry) {
            markAutomaticCallAsExported(
                callLog = callLog,
                stopped = stopped,
                refreshedStopped = effectiveStopped,
                fallbackEntryId = activeCallSession.timesmithEntryId
            )
        } else {
            queueAutomaticCallForDeferredExport(
                callLog = callLog,
                description = finalDescription,
                projectId = finalProjectId,
                tagIds = finalTagIds,
                billable = finalBillable,
                integrationAssignments = finalIntegrationAssignments
            )
        }

        val pausedTimer = resolvePausedTimerToRestoreAfterCallEnd(
            activeCallSession = activeCallSession
        )

        store.clearActiveCallSession()

        if (pausedTimer != null) {
            restorePausedTimer(pausedTimer)
        } else {
            Log.d(TAG, "No paused timer to restore after call end")
        }

        Log.d(TAG, "Call tracking session cleared")
    }

    private suspend fun resolvePausedTimerToRestoreAfterCallEnd(
        activeCallSession: ActiveCallTimeTrackingSession
    ): PausedTimerSnapshot? {
        if (store.hasHeldCallSessions()) {
            val heldCall = store.popHeldCallSession()

            if (heldCall != null) {
                val endedHeldCallLog = resolveEndedHeldCallLogCandidate(
                    heldCall = heldCall,
                    nestedStartedAtMillis = activeCallSession.startedAtMillis
                )

                if (endedHeldCallLog != null) {
                    Log.d(
                        TAG,
                        "Held call snapshot will not be restored because Android call log shows " +
                                "the previous call ended while the nested call was accepted: " +
                                "heldNumber=${heldCall.number}, " +
                                "callLogId=${endedHeldCallLog.id}, " +
                                "start=${endedHeldCallLog.startAtMillis}, " +
                                "duration=${endedHeldCallLog.durationSeconds}"
                    )

                    markDroppedHeldCallAsExportedBestEffort(
                        heldCall = heldCall,
                        callLog = endedHeldCallLog
                    )

                    return resolveExternalTimerToRestoreAfterCallChainEnd(
                        activeCallSession = activeCallSession
                    )
                }

                Log.d(TAG, "Restoring held call session after nested call end")
                return heldCall
            }
        }

        return resolveExternalTimerToRestoreAfterCallChainEnd(
            activeCallSession = activeCallSession
        )
    }

    private fun resolveExternalTimerToRestoreAfterCallChainEnd(
        activeCallSession: ActiveCallTimeTrackingSession
    ): PausedTimerSnapshot? {
        return when {
            activeCallSession.shouldRestorePausedTimer && store.hasExternalPausedTimer() -> {
                Log.d(TAG, "Restoring original non-call Timesmith timer after final call end")
                store.popExternalPausedTimer()
            }

            activeCallSession.shouldRestorePausedTimer -> {
                Log.d(TAG, "Active session expected a paused timer, but none is stored")
                null
            }

            else -> {
                Log.d(TAG, "Active call session was not marked for paused timer restore")
                null
            }
        }
    }

    private suspend fun resolveEndedHeldCallLogCandidate(
        heldCall: PausedTimerSnapshot,
        nestedStartedAtMillis: Long
    ): ResolvedCallLogEntry? {
        val heldStartedAtMillis = heldCall.startedAtMillis ?: return null
        val heldPausedAtMillis = heldCall.pausedAtMillis ?: nestedStartedAtMillis
        val expectedNormalizedNumber = PhoneNumberNormalizer.normalize(heldCall.number)

        val candidates = try {
            callLogResolver.resolveRecentCalls(
                afterMillis = heldStartedAtMillis - CALL_LOG_LOOKBACK_MILLIS,
                limit = CALL_LOG_RESOLUTION_CANDIDATE_LIMIT
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to resolve held-call completion candidates", t)
            emptyList()
        }

        return candidates
            .filter { candidate -> candidate.durationSeconds > 0L }
            .mapNotNull { candidate ->
                val startDiff = abs(candidate.startAtMillis - heldStartedAtMillis)
                if (startDiff > HELD_CALL_START_TOLERANCE_MILLIS) {
                    return@mapNotNull null
                }

                val candidateNormalizedNumber = PhoneNumberNormalizer.normalize(candidate.number)
                if (
                    expectedNormalizedNumber != null &&
                    candidateNormalizedNumber != null &&
                    expectedNormalizedNumber != candidateNormalizedNumber
                ) {
                    return@mapNotNull null
                }

                val candidateEndedAtMillis = candidate.startAtMillis +
                        (candidate.durationSeconds.coerceAtLeast(0L) * 1_000L)

                val endDiffFromNestedStart = abs(candidateEndedAtMillis - nestedStartedAtMillis)
                val endDiffFromPause = abs(candidateEndedAtMillis - heldPausedAtMillis)
                val bestEndDiff = minOf(endDiffFromNestedStart, endDiffFromPause)

                if (bestEndDiff > HELD_CALL_END_TOLERANCE_MILLIS) {
                    return@mapNotNull null
                }

                candidate to (startDiff + bestEndDiff)
            }
            .minByOrNull { (_, score) -> score }
            ?.first
    }

    private suspend fun markDroppedHeldCallAsExportedBestEffort(
        heldCall: PausedTimerSnapshot,
        callLog: ResolvedCallLogEntry
    ) {
        val heldEntryId = heldCall.timesmithEntryId?.takeIf { it.isNotBlank() }
        if (heldEntryId == null) {
            Log.d(TAG, "Cannot mark dropped held call as exported: missing held Timesmith entry id")
            return
        }

        val refreshedHeldEntry = refreshStoppedEntryWithRetry(heldEntryId)

        if (refreshedHeldEntry != null) {
            markAutomaticCallAsExported(
                callLog = callLog,
                stopped = null,
                refreshedStopped = refreshedHeldEntry,
                fallbackEntryId = heldEntryId
            )
        } else {
            exportedCallsStore.markExported(callLog.id, heldEntryId)
            Log.d(
                TAG,
                "Marked dropped held call as exported using stored entry id: " +
                        "callLogId=${callLog.id}, timeEntryId=$heldEntryId"
            )
        }
    }

    private fun resolveSafeStartNumberForNewSession(
        rawNumber: String?,
        previousActiveCallSession: ActiveCallTimeTrackingSession?,
        isNestedCallStart: Boolean,
        wasIncomingAcceptedDuringActiveCall: Boolean
    ): String? {
        if (!isNestedCallStart || !wasIncomingAcceptedDuringActiveCall) {
            return rawNumber
        }

        val previousNumber = previousActiveCallSession?.number
        val normalizedRaw = PhoneNumberNormalizer.normalize(rawNumber)
        val normalizedPrevious = PhoneNumberNormalizer.normalize(previousNumber)

        if (normalizedRaw == null) {
            Log.d(
                TAG,
                "Nested accepted call number is unknown at start. Starting with defaults; " +
                        "final number/project/tags/integrations will be resolved from call log on end."
            )
            return null
        }

        if (normalizedPrevious != null && normalizedRaw == normalizedPrevious) {
            Log.w(
                TAG,
                "Nested accepted call reported the same number as the held call. " +
                        "Treating it as stale first-call number to avoid copying first-call mapping. " +
                        "rawNumber=$rawNumber, previousNumber=$previousNumber"
            )
            return null
        }

        return rawNumber
    }

    private suspend fun shouldIgnoreNestedStartBecauseIncomingWasRejected(
        event: CallMonitorEvent.CallStarted
    ): Boolean {
        val expectedNumber = event.number

        repeat(NESTED_REJECTED_CALL_LOG_CHECK_ATTEMPTS) { attempt ->
            if (attempt > 0) {
                delay(NESTED_REJECTED_CALL_LOG_CHECK_DELAY_MS)
            }

            val rejectedOrMissed = resolveRejectedOrMissedNestedIncomingCallLogCandidate(
                transitionAtMillis = event.startedAtMillis,
                expectedNumber = expectedNumber
            )

            if (rejectedOrMissed != null) {
                Log.d(
                    TAG,
                    "Detected rejected/missed in-call incoming call before nested timer start: " +
                            "callLogId=${rejectedOrMissed.id}, " +
                            "type=${rejectedOrMissed.type}, " +
                            "number=${rejectedOrMissed.number}, " +
                            "duration=${rejectedOrMissed.durationSeconds}, " +
                            "attempt=${attempt + 1}"
                )
                return true
            }
        }

        return false
    }

    private suspend fun resolveRejectedOrMissedNestedIncomingCallLogCandidate(
        transitionAtMillis: Long,
        expectedNumber: String?
    ): ResolvedCallLogEntry? {
        val expectedNormalizedNumber = PhoneNumberNormalizer.normalize(expectedNumber)

        val candidates = try {
            callLogResolver.resolveRecentCalls(
                afterMillis = transitionAtMillis - NESTED_REJECTED_CALL_LOG_LOOKBACK_MILLIS,
                limit = CALL_LOG_RESOLUTION_CANDIDATE_LIMIT
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to resolve rejected nested incoming call-log candidates", t)
            emptyList()
        }

        return candidates
            .filter { candidate ->
                candidate.durationSeconds == 0L &&
                        (candidate.type == CallLog.Calls.MISSED_TYPE ||
                                candidate.type == CallLog.Calls.REJECTED_TYPE)
            }
            .mapNotNull { candidate ->
                val startDiff = abs(candidate.startAtMillis - transitionAtMillis)
                if (startDiff > NESTED_REJECTED_CALL_LOG_START_TOLERANCE_MILLIS) {
                    return@mapNotNull null
                }

                val candidateNormalizedNumber = PhoneNumberNormalizer.normalize(candidate.number)
                if (
                    expectedNormalizedNumber != null &&
                    candidateNormalizedNumber != null &&
                    expectedNormalizedNumber != candidateNormalizedNumber
                ) {
                    return@mapNotNull null
                }

                candidate to startDiff
            }
            .minByOrNull { (_, score) -> score }
            ?.first
    }

    private suspend fun pauseActiveCallSessionForNestedCall(
        activeCallSession: ActiveCallTimeTrackingSession
    ): Boolean {
        Log.d(
            TAG,
            "Nested call start detected. Pausing active call timer: " +
                    "entryId=${activeCallSession.timesmithEntryId}, " +
                    "number=${activeCallSession.number}, " +
                    "startedAtMillis=${activeCallSession.startedAtMillis}"
        )

        val localOnlySession = isLocalOnlySessionId(activeCallSession.timesmithEntryId)

        val stopped = if (localOnlySession) {
            null
        } else {
            try {
                timesmithRepository.stopCurrentTimer()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to stop active call timer before nested call start", t)
                return false
            }
        }

        val refreshedStopped = if (localOnlySession) {
            null
        } else {
            refreshStoppedEntryWithRetry(
                entryId = stopped?.id ?: activeCallSession.timesmithEntryId
            )
        }

        val snapshotProjectId = refreshedStopped?.projectId ?: stopped?.projectId ?: activeCallSession.projectId
        val snapshotTagIds = when {
            refreshedStopped != null -> refreshedStopped.safeTagIds
            stopped != null -> stopped.safeTagIds
            else -> activeCallSession.safeTagIds
        }
        val snapshotBillable = refreshedStopped?.billable ?: stopped?.billable ?: activeCallSession.billable
        val snapshotDescription = refreshedStopped?.description
            ?: stopped?.description
            ?: buildDescription(
                displayName = resolveDisplayNameForNumber(activeCallSession.number),
                number = activeCallSession.number
            )

        val serverAssignments = resolveIntegrationAssignmentsFromEntryLinks(
            entry = refreshedStopped ?: stopped,
            context = "paused active call before nested call"
        )

        val snapshotAssignments = when {
            serverAssignments.isNotEmpty() -> serverAssignments
            else -> activeCallSession.safeIntegrationAssignments
        }

        if (!localOnlySession && refreshedStopped != null) {
            runCatching {
                linkIntegrationsBestEffort(
                    entryId = refreshedStopped.id,
                    assignments = snapshotAssignments,
                    context = "after pausing active call before nested call"
                )
            }.onFailure { throwable ->
                Log.w(TAG, "Could not link paused active call segment before nested call", throwable)
            }
        }

        store.pushHeldCallSession(
            PausedTimerSnapshot(
                description = snapshotDescription.orEmpty().ifBlank { "Call" },
                billable = snapshotBillable,
                projectId = snapshotProjectId,
                tagIds = snapshotTagIds,
                integrationAssignments = snapshotAssignments,
                number = activeCallSession.number,
                contactLookupKey = activeCallSession.contactLookupKey,
                startedAtMillis = activeCallSession.startedAtMillis,
                timesmithEntryId = refreshedStopped?.id ?: stopped?.id ?: activeCallSession.timesmithEntryId,
                pausedAtMillis = System.currentTimeMillis(),
                isCallSession = true,
                suppressIntegrationAutoMapping = activeCallSession.suppressIntegrationAutoMapping
            )
        )

        store.clearActiveCallSession()

        Log.d(
            TAG,
            "Active call session paused for nested call. " +
                    "stackDepth=${store.getPausedTimerStack().size}, " +
                    "wasLocalOnly=$localOnlySession"
        )

        return true
    }

    private fun startNestedCallLogWatcher(
        sessionEntryId: String,
        startedAtMillis: Long,
        number: String?
    ) {
        scope.launch {
            delay(NESTED_CALL_LOG_WATCH_INITIAL_DELAY_MS)

            repeat(NESTED_CALL_LOG_WATCH_ATTEMPTS) { attempt ->
                val activeSession = store.getActiveCallSession()
                if (activeSession?.timesmithEntryId != sessionEntryId) {
                    Log.d(
                        TAG,
                        "Nested call watcher stopped: active session changed. " +
                                "watchedEntryId=$sessionEntryId, activeEntryId=${activeSession?.timesmithEntryId}"
                    )
                    return@launch
                }

                val matchedCallLog = resolveFinishedNestedCallLogCandidate(
                    startedAtMillis = startedAtMillis,
                    expectedNumber = number
                )

                if (matchedCallLog != null) {
                    val endedAtMillis = matchedCallLog.startAtMillis +
                            (matchedCallLog.durationSeconds.coerceAtLeast(0L) * 1_000L)

                    Log.d(
                        TAG,
                        "Nested call watcher detected finished nested call: " +
                                "callLogId=${matchedCallLog.id}, " +
                                "number=${matchedCallLog.number}, " +
                                "duration=${matchedCallLog.durationSeconds}, " +
                                "attempt=${attempt + 1}"
                    )

                    handleCallEnded(
                        CallMonitorEvent.CallEnded(
                            endedAtMillis = endedAtMillis
                        )
                    )
                    return@launch
                }

                delay(NESTED_CALL_LOG_WATCH_DELAY_MS)
            }

            Log.d(
                TAG,
                "Nested call watcher finished without detecting call-log completion: " +
                        "entryId=$sessionEntryId"
            )
        }
    }

    private suspend fun resolveFinishedNestedCallLogCandidate(
        startedAtMillis: Long,
        expectedNumber: String?
    ): ResolvedCallLogEntry? {
        val expectedNormalizedNumber = PhoneNumberNormalizer.normalize(expectedNumber)

        val candidates = try {
            callLogResolver.resolveRecentCalls(
                afterMillis = startedAtMillis - CALL_LOG_LOOKBACK_MILLIS,
                limit = CALL_LOG_RESOLUTION_CANDIDATE_LIMIT
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to resolve nested call-log candidates", t)
            emptyList()
        }

        return candidates
            .filter { candidate -> candidate.durationSeconds > 0L }
            .mapNotNull { candidate ->
                val startDiff = abs(candidate.startAtMillis - startedAtMillis)
                if (startDiff > NESTED_CALL_LOG_START_TOLERANCE_MILLIS) {
                    return@mapNotNull null
                }

                val candidateNormalizedNumber = PhoneNumberNormalizer.normalize(candidate.number)
                if (
                    expectedNormalizedNumber != null &&
                    candidateNormalizedNumber != null &&
                    expectedNormalizedNumber != candidateNormalizedNumber
                ) {
                    return@mapNotNull null
                }

                candidate to startDiff
            }
            .minByOrNull { (_, score) -> score }
            ?.first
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
            type = CallLog.Calls.OUTGOING_TYPE,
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
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return null
        val endMillis = safeEntry.endTime
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return null

        if (endMillis < startMillis) {
            return null
        }

        return (endMillis - startMillis) / 1000L
    }

    private suspend fun refreshStoppedEntryWithRetry(entryId: String?): TimesmithTimeEntry? {
        val safeEntryId = entryId ?: return null

        var latest: TimesmithTimeEntry? = null

        repeat(STOPPED_ENTRY_REFRESH_ATTEMPTS) { attempt ->
            if (attempt > 0) {
                delay(STOPPED_ENTRY_REFRESH_DELAY_MS)
            }

            latest = try {
                timesmithRepository.getTimeEntry(safeEntryId)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to refresh stopped entry on attempt=${attempt + 1}", t)
                latest
            }
        }

        Log.d(
            TAG,
            "Stopped entry refresh finished: entryId=$safeEntryId, " +
                    "hasEntry=${latest != null}, links=${latest?.links?.size ?: 0}"
        )

        return latest
    }

    private suspend fun restorePausedTimer(pausedTimer: PausedTimerSnapshot) {
        val restoredTagIds = pausedTimer.safeTagIds

        Log.d(
            TAG,
            "Restoring paused timer: " +
                    "isCallSession=${pausedTimer.isCallSession}, " +
                    "description=${pausedTimer.description}, " +
                    "projectId=${pausedTimer.projectId}, " +
                    "tagIds=$restoredTagIds, " +
                    "billable=${pausedTimer.billable}, " +
                    "integrationAssignments=${pausedTimer.safeIntegrationAssignments.size}"
        )

        try {
            val restored = timesmithRepository.startTimer(
                StartTimesmithTimerRequest(
                    description = pausedTimer.description,
                    billable = pausedTimer.billable,
                    projectId = pausedTimer.projectId,
                    tagIds = restoredTagIds
                )
            )

            linkIntegrationsBestEffort(
                entryId = restored.id,
                assignments = pausedTimer.safeIntegrationAssignments,
                context = "after paused timer restore"
            )

            if (pausedTimer.isCallSession) {
                store.saveActiveCallSession(
                    ActiveCallTimeTrackingSession(
                        timesmithEntryId = restored.id,
                        startedAtMillis = pausedTimer.startedAtMillis ?: System.currentTimeMillis(),
                        projectId = restored.projectId ?: pausedTimer.projectId,
                        tagIds = if (restored.safeTagIds.isNotEmpty()) {
                            restored.safeTagIds
                        } else {
                            restoredTagIds
                        },
                        billable = restored.billable,
                        number = pausedTimer.number,
                        contactLookupKey = pausedTimer.contactLookupKey,
                        shouldRestorePausedTimer = store.hasPausedTimers(),
                        integrationAssignments = pausedTimer.safeIntegrationAssignments,
                        suppressIntegrationAutoMapping = pausedTimer.suppressIntegrationAutoMapping
                    )
                )

                Log.d(
                    TAG,
                    "Paused call timer restored as active call session: " +
                            "entryId=${restored.id}, number=${pausedTimer.number}, " +
                            "remainingStackDepth=${store.getPausedTimerStack().size}"
                )
            } else {
                Log.d(TAG, "Previously paused non-call remote timer restored")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to restore paused timer", t)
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

    private fun saveLocalOnlyActiveSession(
        event: CallMonitorEvent.CallStarted,
        assignment: ResolvedCallAssignment,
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
                shouldRestorePausedTimer = false,
                integrationAssignments = assignment.safeIntegrationAssignments,
                suppressIntegrationAutoMapping = assignment.suppressIntegrationAutoMapping
            )
        )

        Log.d(
            TAG,
            "Local-only active call session saved: entryId=$localOnlySessionId, projectId=${assignment.projectId}, tagIds=${assignment.safeTagIds}, billable=${assignment.billable}, integrationAssignments=${assignment.safeIntegrationAssignments.size}"
        )
    }

    private suspend fun syncLatestMappingForCallStartBestEffort(
        number: String?
    ) {
        if (number.isNullOrBlank()) return

        val completedBeforeStart = withTimeoutOrNull(CALL_START_MAPPING_SYNC_TIMEOUT_MS) {
            callAssignmentSyncer.syncLatestMappingForNumber(
                number = number,
                forceRefresh = true
            )
        }

        if (completedBeforeStart == null) {
            Log.w(
                TAG,
                "Latest Timesmith mapping sync did not finish before call start timeout. " +
                        "Starting call with cached mapping and continuing sync in background."
            )

            scope.launch {
                runCatching {
                    callAssignmentSyncer.syncLatestMappingForNumber(
                        number = number,
                        forceRefresh = true
                    )
                }.onFailure { throwable ->
                    Log.w(TAG, "Background latest mapping sync after call start failed", throwable)
                }
            }
        } else {
            Log.d(TAG, "Latest Timesmith mapping sync before call start completed: updated=$completedBeforeStart")
        }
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
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment>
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

        val selectedAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = resolvedMapping?.projectId ?: projectId,
            tagIds = resolvedMapping?.tagIds ?: tagIds,
            billable = resolvedMapping?.billable ?: billable,
            explicitIntegrationAssignments = if (resolvedMapping != null && resolvedMapping.suppressIntegrationAutoMapping) {
                emptyList()
            } else resolvedMapping?.integrationAssignments ?: integrationAssignments,
            requiredSyncTagId = requiredSyncTagId,
            suppressIntegrationAutoMapping = resolvedMapping?.suppressIntegrationAutoMapping == true
        )

        val resolvedProjectId = selectedAssignment.projectId
        val resolvedTagIds = selectedAssignment.safeTagIds
        val resolvedBillable = selectedAssignment.billable
        val resolvedIntegrationAssignments = selectedAssignment.safeIntegrationAssignments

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
            billable = resolvedBillable,
            integrationAssignments = resolvedIntegrationAssignments
        )

        when {
            result.exportedCallLogIds.isNotEmpty() -> {
                Log.d(
                    TAG,
                    "Automatic fallback call was exported immediately after call end. integrationAssignments=${resolvedIntegrationAssignments.size}. Link support will be handled by export repository."
                )
            }

            result.queuedCallLogIds.isNotEmpty() -> {
                Log.d(
                    TAG,
                    "Automatic fallback call was queued for later export after reconnect with resolvedProjectId=$resolvedProjectId, resolvedTagIds=$resolvedTagIds, resolvedBillable=$resolvedBillable, integrationAssignments=${resolvedIntegrationAssignments.size}"
                )
            }

            else -> {
                Log.w(TAG, "Automatic fallback call export failed and was not queued")
            }
        }
    }

    private fun isRetryableOfflineFailure(throwable: Throwable): Boolean {
        return when (throwable) {
            is IOException -> true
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

    private suspend fun resolveIntegrationAssignmentsFromEntryLinks(
        entry: TimesmithTimeEntry?,
        context: String
    ): List<TimeEntryIntegrationAssignment> {
        val links = entry?.links.orEmpty()
        if (links.isEmpty()) {
            Log.d(
                TAG,
                "No server integration links on entry: " +
                        "context=$context, " +
                        "timeEntryId=${entry?.id}, " +
                        "hasExplicitLinksPayload=${entry?.hasExplicitLinksPayload}"
            )
            return emptyList()
        }

        val integrations = runCatching {
            timesmithRepository.getCachedIntegrations()
        }.getOrDefault(emptyList())

        val assignments = links.mapNotNull { link ->
            val fallbackIntegrationId = integrations.firstOrNull { adapter ->
                adapter.instances.any { instance ->
                    instance.instanceId == link.instanceId
                }
            }?.id

            link.toIntegrationAssignment(
                fallbackIntegrationId = fallbackIntegrationId
            )
        }
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }

        if (assignments.isNotEmpty()) {
            Log.d(
                TAG,
                "Resolved server integration links from entry: context=$context, " +
                        "timeEntryId=${entry?.id}, assignments=${assignments.size}, " +
                        "hasIssue=${assignments.any { it.hasIssueTarget }}, " +
                        "assignments=${assignments.joinToString { assignment ->
                            "${assignment.normalizedLinkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                        }}"
            )
        }

        return assignments
    }

    private suspend fun linkIntegrationsBestEffort(
        entryId: String?,
        assignments: List<TimeEntryIntegrationAssignment>,
        context: String
    ) {
        val safeEntryId = entryId?.trim().orEmpty()
        if (safeEntryId.isBlank()) return

        val cleanedAssignments = assignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }

        if (cleanedAssignments.isEmpty()) {
            Log.d(TAG, "No integration assignments to link $context")
            return
        }

        val result = integrationLinker.upsertLinks(
            timeEntryId = safeEntryId,
            assignments = cleanedAssignments
        )

        if (result.hasFailures) {
            Log.w(
                TAG,
                "Some integration links failed $context: entryId=$safeEntryId, linked=${result.linkedCount}, failed=${result.failedAssignments.size}"
            )
        } else {
            Log.d(
                TAG,
                "Integration links updated $context: entryId=$safeEntryId, linked=${result.linkedCount}"
            )
        }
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
        private const val CALL_START_MAPPING_SYNC_TIMEOUT_MS = 3000L
        private const val STOPPED_ENTRY_REFRESH_ATTEMPTS = 3
        private const val STOPPED_ENTRY_REFRESH_DELAY_MS = 250L
        private const val LOCAL_ONLY_SESSION_PREFIX = "local-only:"
        private const val SYNTHETIC_CALL_LOG_ID_PREFIX = "synthetic-call-log:"
        private const val NESTED_CALL_LOG_WATCH_INITIAL_DELAY_MS = 1_500L
        private const val NESTED_CALL_LOG_WATCH_DELAY_MS = 1_000L
        private const val NESTED_CALL_LOG_WATCH_ATTEMPTS = 120
        private const val NESTED_CALL_LOG_START_TOLERANCE_MILLIS = 45_000L
        private const val NESTED_REJECTED_CALL_LOG_CHECK_ATTEMPTS = 8
        private const val NESTED_REJECTED_CALL_LOG_CHECK_DELAY_MS = 500L
        private const val NESTED_REJECTED_CALL_LOG_LOOKBACK_MILLIS = 10_000L
        private const val NESTED_REJECTED_CALL_LOG_START_TOLERANCE_MILLIS = 8_000L
        private const val HELD_CALL_START_TOLERANCE_MILLIS = 45_000L
        private const val HELD_CALL_END_TOLERANCE_MILLIS = 45_000L
        private const val TAG = "CallTimeTracking"
    }
}