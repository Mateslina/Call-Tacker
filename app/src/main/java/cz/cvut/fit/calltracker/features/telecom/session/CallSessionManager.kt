package cz.cvut.fit.calltracker.features.telecom.session

import android.telecom.Call
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import kotlinx.coroutines.flow.StateFlow

interface CallSessionManager {

    val state: StateFlow<CallUiState>

    fun onCallAdded(call: Call)

    fun onCallStateChanged(call: Call, telecomState: Int)

    fun updateAudioState(isMuted: Boolean, isSpeakerOn: Boolean)

    fun updateAvailableAudioRoutes(
        currentRoute: AudioRouteOption?,
        availableRoutes: List<AudioRouteOption>
    )

    fun setKeypadVisible(visible: Boolean)

    fun appendDtmfDigit(digit: Char)

    fun clearEnteredDigits()

    fun selectCall(callId: String)

    fun onCallRemoved(call: Call)

    fun dismissPostCall()
}