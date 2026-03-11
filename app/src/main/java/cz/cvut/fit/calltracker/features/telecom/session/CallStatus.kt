package cz.cvut.fit.calltracker.features.telecom.session

/**
 * Application-level representation of the current call state.
 *
 * This hides the raw android.telecom.Call.STATE_* values
 * and provides a simpler model for UI and notifications.
 */
enum class CallStatus {

    /** No call exists. */
    Idle,

    /** Incoming call is ringing. */
    Ringing,

    /** Outgoing call has been initiated but not yet connected. */
    Dialing,

    /** Telecom is connecting the call. */
    Connecting,

    /** Call is active and audio is flowing. */
    Active,

    /** Call has ended but cleanup may still occur. */
    Disconnected
}