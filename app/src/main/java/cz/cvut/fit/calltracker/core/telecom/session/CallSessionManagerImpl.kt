package cz.cvut.fit.calltracker.core.telecom.session

import android.os.SystemClock
import android.telecom.Call
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallSessionManagerImpl @Inject constructor() : CallSessionManager {

    private val _state = MutableStateFlow(CallUiState())
    override val state: StateFlow<CallUiState> = _state

    override fun onCallAdded(call: Call) {
        val number = call.details.handle?.schemeSpecificPart
        val telecomState = call.state

        _state.value = _state.value.copy(
            number = number,
            status = mapTelecomState(telecomState),
            isIncoming = telecomState == Call.STATE_RINGING
        )
    }

    override fun onCallStateChanged(call: Call, telecomState: Int) {
        val number = call.details.handle?.schemeSpecificPart
        val newStatus = mapTelecomState(telecomState)

        val connectedAt =
            if (newStatus == CallStatus.Active && _state.value.connectedAtElapsedRealtime == null)
                SystemClock.elapsedRealtime()
            else
                _state.value.connectedAtElapsedRealtime

        _state.value = _state.value.copy(
            number = number,
            status = newStatus,
            connectedAtElapsedRealtime = connectedAt
        )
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
            Call.STATE_DISCONNECTED -> CallStatus.Disconnected
            else -> CallStatus.Idle
        }
}