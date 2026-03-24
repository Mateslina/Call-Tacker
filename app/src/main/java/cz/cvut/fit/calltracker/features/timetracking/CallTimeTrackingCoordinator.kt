package cz.cvut.fit.calltracker.features.timetracking

import android.provider.CallLog
import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.timetracking.calllog.CallLogResolver
import cz.cvut.fit.calltracker.features.timetracking.calllog.ResolvedCallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitor
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitorEvent
import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.cvut.fit.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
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
    private val settings: TimeTrackingSettings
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
        Log.d(TAG, "handleCallStarted: startedAtMillis=${event.startedAtMillis}")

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
                "Existing remote timer found before call start: id=${currentTimer.id}, description=${currentTimer.description}"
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

        delay(750)

        val earlyCallLog = try {
            callLogResolver.resolveLastCall(
                afterMillis = event.startedAtMillis - 5_000
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to resolve early call log entry", t)
            null
        }

        val mapping = matcher.resolveForNumber(earlyCallLog?.number)

        val projectId = mapping?.projectId ?: settings.getDefaultProject()
        val tagIds = (mapping?.tagIds ?: settings.getDefaultTags()).filter { it.isNotBlank() }
        val billable = mapping?.billable ?: settings.isDefaultBillable()
        val description = buildInitialDescription(earlyCallLog)

        Log.d(
            TAG,
            "Starting remote call timer: description=$description, projectId=$projectId, tagIds=$tagIds, billable=$billable"
        )

        val callTimer = tryStartCallTimerWithRecovery(
            request = StartTimesmithTimerRequest(
                description = description,
                billable = billable,
                projectId = projectId,
                tagIds = tagIds
            )
        )

        if (callTimer == null) {
            Log.e(TAG, "Call timer could not be started")
            return
        }

        store.saveActiveCallSession(
            ActiveCallTimeTrackingSession(
                timesmithEntryId = callTimer.id,
                startedAtMillis = event.startedAtMillis
            )
        )

        Log.d(TAG, "Active call session saved: entryId=${callTimer.id}")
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

        delay(1_000)

        val callLog = try {
            callLogResolver.resolveLastCall(
                afterMillis = activeCallSession.startedAtMillis - 5_000
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to resolve final call log entry", t)
            null
        }

        if (stopped != null && callLog != null) {
            val description = buildFinalDescription(callLog)

            Log.d(
                TAG,
                "Updating stopped call entry: id=${stopped.id}, description=$description"
            )

            try {
                timesmithRepository.updateTimeEntry(
                    id = stopped.id,
                    request = UpdateTimesmithTimeEntryRequest(
                        description = description,
                        billable = stopped.billable,
                        startTime = stopped.startTime,
                        endTime = stopped.endTime ?: stopped.startTime,
                        projectId = stopped.projectId,
                        tagIds = stopped.safeTagIds
                    )
                )

                matcher.saveMapping(
                    number = callLog.number,
                    projectId = stopped.projectId,
                    tagIds = stopped.safeTagIds,
                    billable = stopped.billable
                )

                Log.d(TAG, "Stopped call entry updated and mapping saved")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to update stopped call entry or save mapping", t)
            }
        } else {
            Log.d(
                TAG,
                "Skipping final update. stopped=${stopped != null}, callLog=${callLog != null}"
            )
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

    private suspend fun restorePausedTimer(pausedTimer: PausedTimerSnapshot) {
        Log.d(
            TAG,
            "Restoring previously paused remote timer: description=${pausedTimer.description}, projectId=${pausedTimer.projectId}, tagIds=${pausedTimer.tagIds}, billable=${pausedTimer.billable}"
        )

        try {
            timesmithRepository.startTimer(
                StartTimesmithTimerRequest(
                    description = pausedTimer.description,
                    billable = pausedTimer.billable,
                    projectId = pausedTimer.projectId,
                    tagIds = pausedTimer.tagIds.filter { it.isNotBlank() }
                )
            )
            Log.d(TAG, "Previously paused remote timer restored")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to restore previously paused remote timer", t)
        }
    }

    private suspend fun tryStartCallTimerWithRecovery(
        request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry? {
        return try {
            val started = timesmithRepository.startTimer(request)
            Log.d(TAG, "Remote call timer started successfully: id=${started.id}")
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
                Log.d(TAG, "Remote call timer started after recovery: id=${restarted.id}")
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

    private fun buildInitialDescription(call: ResolvedCallLogEntry?): String {
        val nameOrNumber = call?.displayName ?: call?.number ?: "Telefonát"
        return "Hovor – $nameOrNumber"
    }

    private fun buildFinalDescription(call: ResolvedCallLogEntry): String {
        val nameOrNumber = call.displayName ?: call.number ?: "Neznámé číslo"

        val type = when (call.type) {
            CallLog.Calls.OUTGOING_TYPE -> "Odchozí"
            CallLog.Calls.INCOMING_TYPE -> "Příchozí"
            CallLog.Calls.MISSED_TYPE -> "Zmeškaný"
            else -> "Hovor"
        }

        return "$type hovor – $nameOrNumber"
    }

    private companion object {
        private const val TAG = "CallTimeTracking"
    }
}