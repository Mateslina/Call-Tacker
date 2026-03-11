package cz.cvut.fit.calltracker.features.telecom.session

import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType

data class CallUiState(
    val status: CallStatus = CallStatus.Idle,
    val number: String? = null,
    val displayName: String? = null,
    val formattedNumber: String? = null,
    val isIncoming: Boolean = false,
    val connectedAtElapsedRealtime: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isKeypadVisible: Boolean = false,
    val enteredDigits: String = "",
    val isOnHold: Boolean = false,
    val canHold: Boolean = false,
    val canSwap: Boolean = false,
    val canMerge: Boolean = false,
    val currentAudioRoute: AudioRouteOption? = null,
    val availableAudioRoutes: List<AudioRouteOption> = emptyList()
) {

    val hasCall: Boolean
        get() = status != CallStatus.Idle && status != CallStatus.Disconnected

    val title: String
        get() = displayName ?: formattedNumber ?: number ?: "Unknown"

    val subtitle: String?
        get() = if (displayName != null) formattedNumber ?: number else null

    val statusLabel: String
        get() = when {
            isOnHold -> "On hold"
            status == CallStatus.Idle -> "No call"
            status == CallStatus.Ringing && isIncoming -> "Incoming call"
            status == CallStatus.Ringing -> "Ringing"
            status == CallStatus.Dialing -> "Calling…"
            status == CallStatus.Connecting -> "Connecting…"
            status == CallStatus.Active -> "In call"
            status == CallStatus.Disconnected -> "Call ended"
            else -> "Call"
        }

    val audioRouteLabel: String
        get() = currentAudioRoute?.label ?: "Audio"

    val isBluetoothActive: Boolean
        get() = currentAudioRoute?.type == AudioRouteType.BLUETOOTH
}