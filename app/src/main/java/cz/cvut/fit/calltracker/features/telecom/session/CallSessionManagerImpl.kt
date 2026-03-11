package cz.cvut.fit.calltracker.features.telecom.session

import android.os.SystemClock
import android.telecom.Call
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.contacts.CallerInfoResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallSessionManagerImpl @Inject constructor(
    private val callerInfoResolver: CallerInfoResolver
) : CallSessionManager {

    private val _state = MutableStateFlow(CallUiState())
    override val state: StateFlow<CallUiState> = _state

    override fun onCallAdded(call: Call) {
        val number = call.details.handle?.schemeSpecificPart
        val info = callerInfoResolver.resolve(number)

        _state.value = _state.value.copy(
            number = info.rawNumber,
            formattedNumber = info.formattedNumber,
            displayName = info.displayName,
            status = mapTelecomState(call.state),
            isIncoming = call.state == Call.STATE_RINGING,
            isOnHold = call.state == Call.STATE_HOLDING,
            canHold = call.details.can(Call.Details.CAPABILITY_HOLD),
            canSwap = call.details.can(Call.Details.CAPABILITY_SWAP_CONFERENCE),
            canMerge = call.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)
        )
    }

    override fun onCallStateChanged(call: Call, telecomState: Int) {
        val number = call.details.handle?.schemeSpecificPart
        val info = callerInfoResolver.resolve(number)
        val newStatus = mapTelecomState(telecomState)

        val connectedAt = when {
            newStatus == CallStatus.Active && _state.value.connectedAtElapsedRealtime == null ->
                SystemClock.elapsedRealtime()
            else -> _state.value.connectedAtElapsedRealtime
        }

        _state.value = _state.value.copy(
            number = info.rawNumber,
            formattedNumber = info.formattedNumber,
            displayName = info.displayName,
            status = newStatus,
            connectedAtElapsedRealtime = connectedAt,
            isOnHold = telecomState == Call.STATE_HOLDING,
            canHold = call.details.can(Call.Details.CAPABILITY_HOLD),
            canSwap = call.details.can(Call.Details.CAPABILITY_SWAP_CONFERENCE),
            canMerge = call.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)
        )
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
            isSpeakerOn = currentRoute?.type == AudioRouteType.SPEAKER
        )
    }

    override fun setKeypadVisible(visible: Boolean) {
        _state.value = _state.value.copy(isKeypadVisible = visible)
    }

    override fun appendDtmfDigit(digit: Char) {
        _state.value = _state.value.copy(
            enteredDigits = _state.value.enteredDigits + digit
        )
    }

    override fun clearEnteredDigits() {
        _state.value = _state.value.copy(enteredDigits = "")
    }

    override fun onCallRemoved() {
        _state.value = CallUiState()
    }

    private fun mapTelecomState(state: Int): CallStatus =
        when (state) {
            Call.STATE_RINGING -> CallStatus.Ringing
            Call.STATE_DIALING -> CallStatus.Dialing
            Call.STATE_CONNECTING -> CallStatus.Connecting
            Call.STATE_ACTIVE -> CallStatus.Active
            Call.STATE_HOLDING -> CallStatus.Active
            Call.STATE_DISCONNECTED -> CallStatus.Disconnected
            else -> CallStatus.Idle
        }
}