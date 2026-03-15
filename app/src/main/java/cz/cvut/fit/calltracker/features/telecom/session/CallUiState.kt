package cz.cvut.fit.calltracker.features.telecom.session

import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteOption
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType

data class CallUiState(
    val calls: List<CallItemUiState> = emptyList(),
    val primaryCallId: String? = null,
    val incomingCallId: String? = null,
    val selectedCallId: String? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isKeypadVisible: Boolean = false,
    val enteredDigits: String = "",
    val currentAudioRoute: AudioRouteOption? = null,
    val availableAudioRoutes: List<AudioRouteOption> = emptyList(),
    val lastEndedCall: EndedCallUiState? = null
) {

    val primaryCall: CallItemUiState?
        get() = calls.firstOrNull { it.id == primaryCallId }

    val incomingCall: CallItemUiState?
        get() = calls.firstOrNull { it.id == incomingCallId }

    val selectedCall: CallItemUiState?
        get() = calls.firstOrNull { it.id == selectedCallId }

    val secondaryCalls: List<CallItemUiState>
        get() {
            val hiddenIds = setOfNotNull(primaryCallId, incomingCallId)
            return calls.filterNot { it.id in hiddenIds }
        }

    private val displayCall: CallItemUiState?
        get() = incomingCall ?: selectedCall ?: primaryCall ?: calls.firstOrNull()

    val hasCall: Boolean
        get() = calls.any { it.status != CallStatus.Disconnected }

    val status: CallStatus
        get() = displayCall?.status ?: CallStatus.Idle

    val number: String?
        get() = displayCall?.number

    val displayName: String?
        get() = displayCall?.displayName

    val formattedNumber: String?
        get() = displayCall?.formattedNumber

    val isIncoming: Boolean
        get() = displayCall?.isIncoming ?: false

    val connectedAtElapsedRealtime: Long?
        get() = displayCall?.connectedAtElapsedRealtime

    val isOnHold: Boolean
        get() = displayCall?.isOnHold ?: false

    val canHold: Boolean
        get() = displayCall?.canHold ?: false

    val canSwap: Boolean
        get() = displayCall?.canSwap ?: false

    val canMerge: Boolean
        get() = displayCall?.canMerge ?: false

    val title: String
        get() = displayCall?.title ?: "Unknown"

    val subtitle: String?
        get() = displayCall?.subtitle

    val statusLabel: String
        get() = displayCall?.statusLabel ?: "No call"

    val audioRouteLabel: String
        get() = currentAudioRoute?.label ?: "Audio"

    val isBluetoothActive: Boolean
        get() = currentAudioRoute?.type == AudioRouteType.BLUETOOTH

    val hasPostCall: Boolean
        get() = lastEndedCall != null
}

data class CallItemUiState(
    val id: String,
    val status: CallStatus,
    val number: String? = null,
    val displayName: String? = null,
    val formattedNumber: String? = null,
    val isIncoming: Boolean = false,
    val connectedAtElapsedRealtime: Long? = null,
    val isOnHold: Boolean = false,
    val canHold: Boolean = false,
    val canSwap: Boolean = false,
    val canMerge: Boolean = false
) {
    val title: String
        get() = displayName ?: formattedNumber ?: number ?: "Unknown"

    val subtitle: String?
        get() = if (displayName != null) formattedNumber ?: number else null

    val statusLabel: String
        get() = when {
            isOnHold -> "On hold"
            status == CallStatus.Ringing && isIncoming -> "Incoming call"
            status == CallStatus.Ringing -> "Ringing"
            status == CallStatus.Dialing -> "Calling…"
            status == CallStatus.Connecting -> "Connecting…"
            status == CallStatus.Active -> "In call"
            status == CallStatus.Disconnected -> "Disconnected"
            else -> "Idle"
        }
}

data class EndedCallUiState(
    val id: String,
    val title: String,
    val subtitle: String?,
    val number: String?,
    val durationSeconds: Long,
    val endedAtMillis: Long,
    val summaryLabel: String
)