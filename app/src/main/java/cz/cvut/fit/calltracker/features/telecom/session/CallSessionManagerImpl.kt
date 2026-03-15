package cz.cvut.fit.calltracker.features.telecom.session

import android.os.SystemClock
import android.telecom.Call
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import cz.cvut.fit.calltracker.features.telecom.contacts.CallerInfoResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallSessionManagerImpl @Inject constructor(
    private val callerInfoResolver: CallerInfoResolver,
    private val telecomCallStore: TelecomCallStore
) : CallSessionManager {

    private data class TrackedCall(
        val id: String,
        val telecomState: Int,
        val number: String?,
        val displayName: String?,
        val formattedNumber: String?,
        val isIncoming: Boolean,
        val connectedAtElapsedRealtime: Long?,
        val wasEverDialingOrConnecting: Boolean
    )

    private val trackedCalls = LinkedHashMap<String, TrackedCall>()

    private val _state = MutableStateFlow(CallUiState())
    override val state: StateFlow<CallUiState> = _state

    override fun onCallAdded(call: Call) {
        val id = telecomCallStore.addOrGetId(call)

        trackedCalls[id] = buildTrackedCall(
            id = id,
            call = call,
            telecomState = call.state,
            previous = trackedCalls[id]
        )

        recomputeState(lastEndedCallOverride = null)
    }

    override fun onCallStateChanged(call: Call, telecomState: Int) {
        val id = telecomCallStore.getId(call) ?: telecomCallStore.addOrGetId(call)

        trackedCalls[id] = buildTrackedCall(
            id = id,
            call = call,
            telecomState = telecomState,
            previous = trackedCalls[id]
        )

        recomputeState(lastEndedCallOverride = null)
    }

    override fun updateAudioState(isMuted: Boolean, isSpeakerOn: Boolean) {
        _state.value = _state.value.copy(
            isMuted = isMuted,
            isSpeakerOn = isSpeakerOn
        )
    }

    override fun updateAvailableAudioRoutes(
        currentRoute: AudioRouteOption?,
        availableRoutes: List<AudioRouteOption>
    ) {
        _state.value = _state.value.copy(
            currentAudioRoute = currentRoute,
            availableAudioRoutes = availableRoutes,
            isSpeakerOn = currentRoute?.type?.name == "SPEAKER"
        )
    }

    override fun setKeypadVisible(visible: Boolean) {
        _state.value = _state.value.copy(
            isKeypadVisible = visible,
            enteredDigits = if (visible) _state.value.enteredDigits else ""
        )
    }

    override fun appendDtmfDigit(digit: Char) {
        _state.value = _state.value.copy(
            enteredDigits = _state.value.enteredDigits + digit
        )
    }

    override fun clearEnteredDigits() {
        _state.value = _state.value.copy(enteredDigits = "")
    }

    override fun selectCall(callId: String) {
        if (_state.value.calls.none { it.id == callId }) return
        _state.value = _state.value.copy(selectedCallId = callId)
    }

    override fun onCallRemoved(call: Call) {
        val id = telecomCallStore.remove(call) ?: return
        val removed = trackedCalls.remove(id) ?: return

        val hasAnotherLiveCall = trackedCalls.values.any {
            mapTelecomState(it.telecomState) != CallStatus.Disconnected
        }

        val endedCall = if (!hasAnotherLiveCall && shouldShowPostCallFor(removed)) {
            buildEndedCall(removed)
        } else {
            null
        }

        recomputeState(lastEndedCallOverride = endedCall)
    }

    override fun dismissPostCall() {
        _state.value = _state.value.copy(lastEndedCall = null)
    }

    private fun recomputeState(
        lastEndedCallOverride: EndedCallUiState?
    ) {
        val previous = _state.value

        val callItems = trackedCalls.values.map { tracked ->
            val telecomCall = telecomCallStore.getCall(tracked.id)
            val details = telecomCall?.details

            CallItemUiState(
                id = tracked.id,
                status = mapTelecomState(tracked.telecomState),
                number = tracked.number,
                displayName = tracked.displayName,
                formattedNumber = tracked.formattedNumber,
                isIncoming = tracked.isIncoming,
                connectedAtElapsedRealtime = tracked.connectedAtElapsedRealtime,
                isOnHold = tracked.telecomState == Call.STATE_HOLDING,
                canHold = details?.can(Call.Details.CAPABILITY_HOLD) == true,
                canSwap = details?.can(Call.Details.CAPABILITY_SWAP_CONFERENCE) == true,
                canMerge = details?.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) == true
            )
        }

        val incomingCallId = selectIncomingCallId(callItems)
        val primaryCallId = selectPrimaryCallId(callItems)

        val acceptedIncomingCallId = when {
            previous.incomingCallId != null &&
                    incomingCallId == null &&
                    callItems.any { it.id == previous.incomingCallId } -> {
                previous.incomingCallId
            }

            else -> null
        }

        val selectedCallId = when {
            acceptedIncomingCallId != null -> acceptedIncomingCallId
            incomingCallId != null -> incomingCallId
            previous.selectedCallId != null && callItems.any { it.id == previous.selectedCallId } ->
                previous.selectedCallId
            primaryCallId != null -> primaryCallId
            else -> null
        }

        val hasLiveCall = callItems.any { it.status != CallStatus.Disconnected }

        _state.value = previous.copy(
            calls = callItems,
            primaryCallId = primaryCallId,
            incomingCallId = incomingCallId,
            selectedCallId = selectedCallId,
            lastEndedCall = if (hasLiveCall) null else lastEndedCallOverride
        )
    }

    private fun buildTrackedCall(
        id: String,
        call: Call,
        telecomState: Int,
        previous: TrackedCall?
    ): TrackedCall {
        val number = call.details.handle?.schemeSpecificPart
        val info = callerInfoResolver.resolve(number)

        val connectedAt = when {
            telecomState == Call.STATE_ACTIVE && previous?.connectedAtElapsedRealtime == null ->
                SystemClock.elapsedRealtime()

            telecomState == Call.STATE_ACTIVE ->
                previous?.connectedAtElapsedRealtime

            else ->
                previous?.connectedAtElapsedRealtime
        }

        val isIncoming = previous?.isIncoming ?: (telecomState == Call.STATE_RINGING)

        val wasEverDialingOrConnecting =
            previous?.wasEverDialingOrConnecting == true ||
                    (!isIncoming && telecomState in setOf(Call.STATE_DIALING, Call.STATE_CONNECTING))

        return TrackedCall(
            id = id,
            telecomState = telecomState,
            number = info.rawNumber,
            displayName = info.displayName,
            formattedNumber = info.formattedNumber,
            isIncoming = isIncoming,
            connectedAtElapsedRealtime = connectedAt,
            wasEverDialingOrConnecting = wasEverDialingOrConnecting
        )
    }

    private fun shouldShowPostCallFor(removed: TrackedCall): Boolean {
        val wasConnected = removed.connectedAtElapsedRealtime != null
        if (wasConnected) {
            return true
        }

        val wasOutgoingAttemptThatNeverConnected =
            !removed.isIncoming && removed.wasEverDialingOrConnecting

        return wasOutgoingAttemptThatNeverConnected
    }

    private fun buildEndedCall(
        removed: TrackedCall
    ): EndedCallUiState {
        val title = removed.displayName ?: removed.formattedNumber ?: removed.number ?: "Unknown"
        val subtitle = if (removed.displayName != null) {
            removed.formattedNumber ?: removed.number
        } else {
            null
        }

        val durationSeconds = removed.connectedAtElapsedRealtime
            ?.let { connectedAt ->
                ((SystemClock.elapsedRealtime() - connectedAt) / 1000L).coerceAtLeast(0L)
            }
            ?: 0L

        val summaryLabel = when {
            removed.connectedAtElapsedRealtime != null -> "Call ended"
            !removed.isIncoming && removed.wasEverDialingOrConnecting -> "Call not connected"
            else -> "Call ended"
        }

        return EndedCallUiState(
            id = removed.id,
            title = title,
            subtitle = subtitle,
            number = removed.number ?: removed.formattedNumber,
            durationSeconds = durationSeconds,
            endedAtMillis = System.currentTimeMillis(),
            summaryLabel = summaryLabel
        )
    }

    private fun selectIncomingCallId(calls: List<CallItemUiState>): String? {
        return calls
            .firstOrNull { it.status == CallStatus.Ringing && it.isIncoming }
            ?.id
    }

    private fun selectPrimaryCallId(calls: List<CallItemUiState>): String? {
        return calls
            .sortedWith(
                compareBy<CallItemUiState> { priorityForPrimary(it) }
                    .thenByDescending { it.connectedAtElapsedRealtime ?: 0L }
            )
            .firstOrNull()
            ?.id
    }

    private fun priorityForPrimary(call: CallItemUiState): Int {
        return when {
            call.status == CallStatus.Active && !call.isOnHold -> 0
            call.status == CallStatus.Connecting -> 1
            call.status == CallStatus.Dialing -> 2
            call.isOnHold -> 3
            call.status == CallStatus.Ringing -> 4
            call.status == CallStatus.Disconnected -> 6
            else -> 5
        }
    }

    private fun mapTelecomState(state: Int): CallStatus {
        return when (state) {
            Call.STATE_RINGING -> CallStatus.Ringing
            Call.STATE_DIALING -> CallStatus.Dialing
            Call.STATE_CONNECTING -> CallStatus.Connecting
            Call.STATE_ACTIVE,
            Call.STATE_HOLDING -> CallStatus.Active
            Call.STATE_DISCONNECTED -> CallStatus.Disconnected
            else -> CallStatus.Idle
        }
    }
}