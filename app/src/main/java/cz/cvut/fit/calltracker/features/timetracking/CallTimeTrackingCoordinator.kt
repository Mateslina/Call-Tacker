package cz.cvut.fit.calltracker.features.timetracking

import android.provider.CallLog
import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.timetracking.calllog.CallLogResolver
import cz.cvut.fit.calltracker.features.timetracking.calllog.ResolvedCallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitor
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitorEvent
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore.CallEntryContext
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore.LastCallContext
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.cvut.fit.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
import cz.cvut.fit.calltracker.features.timetracking.model.CallAssignmentProfile
import cz.cvut.fit.calltracker.features.timetracking.model.PausedTimerSnapshot
import cz.cvut.fit.calltracker.features.timetracking.settings.TimeTrackingSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
    private val callSessionManager: CallSessionManager
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

        val startNumber = resolveBestStartNumber(event.number)
        val resolvedMapping = matcher.resolveForNumber(startNumber)

        val assignment = CallAssignmentProfile(
            projectId = resolvedMapping?.projectId ?: settings.getDefaultProject(),
            tagIds = (resolvedMapping?.tagIds ?: settings.getDefaultTags()).filter { it.isNotBlank() },
            billable = resolvedMapping?.billable ?: settings.isDefaultBillable()
        )

        val description = buildInitialDescription(startNumber)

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
        val savedTagIds = if (callTimer.safeTagIds.isNotEmpty()) {
            callTimer.safeTagIds
        } else {
            assignment.safeTagIds
        }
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

        delay(1_000)

        val callLog = try {
            callLogResolver.resolveLastCall(
                afterMillis = activeCallSession.startedAtMillis - 5_000
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to resolve final call log entry", t)
            null
        }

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

        val finalEntryId = refreshedStopped?.id ?: stopped?.id
        if (finalEntryId != null) {
            store.saveCallEntryContext(
                entryId = finalEntryId,
                context = CallEntryContext(
                    number = finalNumber,
                    contactLookupKey = finalContactLookupKey
                )
            )
        }

        val finalProjectId = mergeProjectId(
            remotePrimary = refreshedStopped?.projectId,
            remoteFallback = stopped?.projectId,
            localFallback = activeCallSession.projectId
        )

        val finalTagIds = mergeTagIds(
            remotePrimary = refreshedStopped?.safeTagIds,
            remoteFallback = stopped?.safeTagIds,
            localFallback = activeCallSession.tagIds
        )

        val finalBillable = refreshedStopped?.billable ?: stopped?.billable ?: activeCallSession.billable
        val finalStartTime = refreshedStopped?.startTime ?: stopped?.startTime
        val finalEndTime = refreshedStopped?.endTime ?: stopped?.endTime ?: finalStartTime

        Log.d(
            TAG,
            "Final merged assignment: projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
        )

        if (stopped != null && finalStartTime != null && finalEndTime != null) {
            val description = buildFinalDescription(callLog, activeCallSession.number)

            Log.d(
                TAG,
                "Updating stopped call entry: id=${stopped.id}, description=$description, projectId=$finalProjectId, tagIds=$finalTagIds, billable=$finalBillable"
            )

            try {
                timesmithRepository.updateTimeEntry(
                    id = stopped.id,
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
                "Skipping final update. stopped=${stopped != null}, finalStartTime=$finalStartTime, finalEndTime=$finalEndTime"
            )

            if (stopped != null) {
                try {
                    matcher.saveMappingForContext(
                        normalizedNumber = finalNormalizedNumber,
                        contactLookupKey = finalContactLookupKey,
                        projectId = finalProjectId,
                        tagIds = finalTagIds,
                        billable = finalBillable
                    )
                    Log.d(TAG, "Mapping saved from merged state even without final description update")
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to save mapping without final description update", t)
                }
            }
        }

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

    private suspend fun resolveBestStartNumber(eventNumber: String?): String? {
        eventNumber
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        repeat(5) { attempt ->
            val telecomNumber =
                callSessionManager.state.value.primaryCall?.number
                    ?: callSessionManager.state.value.number

            if (!telecomNumber.isNullOrBlank()) {
                Log.d(TAG, "Resolved start number from telecom session on attempt=${attempt + 1}: $telecomNumber")
                return telecomNumber
            }

            delay(150)
        }

        return null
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

    private fun buildInitialDescription(number: String?): String {
        val nameOrNumber = number ?: "Telefonát"
        return "Hovor – $nameOrNumber"
    }

    private fun buildFinalDescription(call: ResolvedCallLogEntry?, fallbackNumber: String?): String {
        val nameOrNumber = call?.displayName ?: call?.number ?: fallbackNumber ?: "Neznámé číslo"

        val type = when (call?.type) {
            CallLog.Calls.OUTGOING_TYPE -> "Odchozí"
            CallLog.Calls.INCOMING_TYPE -> "Příchozí"
            CallLog.Calls.MISSED_TYPE -> "Zmeškaný"
            else -> "Hovor"
        }

        return "$type hovor – $nameOrNumber"
    }

    private fun entrySummary(entry: TimesmithTimeEntry?): String {
        if (entry == null) return "null"
        return "id=${entry.id}, description=${entry.description}, projectId=${entry.projectId}, tagIds=${entry.safeTagIds}, billable=${entry.billable}, startTime=${entry.startTime}, endTime=${entry.endTime}, duration=${entry.duration}"
    }

    private companion object {
        private const val TAG = "CallTimeTracking"
    }
}