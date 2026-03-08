package cz.cvut.fit.calltracker.core.telecom.session

/**
 * UI-facing representation of the current call session.
 *
 * This is the single source of truth for:
 * - activities
 * - notifications
 * - composable functions
 *
 * It intentionally hides the raw telecom API.
 */
data class CallUiState(

    /** Current call lifecycle state */
    val status: CallStatus = CallStatus.Idle,

    /** Phone number of the remote party (if available) */
    val number: String? = null,

    /** Whether the call was incoming */
    val isIncoming: Boolean = false,

    /**
     * Timestamp when the call became ACTIVE.
     * Uses SystemClock.elapsedRealtime() so it survives
     * system clock changes.
     */
    val connectedAtElapsedRealtime: Long? = null
) {

    /** True if there is currently any call session */
    val hasCall: Boolean
        get() = status != CallStatus.Idle && status != CallStatus.Disconnected

    /** True if the call is ringing */
    val isRinging: Boolean
        get() = status == CallStatus.Ringing

    /** True if the call is ongoing (dialing/connecting/active) */
    val isOngoing: Boolean
        get() = status == CallStatus.Dialing ||
                status == CallStatus.Connecting ||
                status == CallStatus.Active
}