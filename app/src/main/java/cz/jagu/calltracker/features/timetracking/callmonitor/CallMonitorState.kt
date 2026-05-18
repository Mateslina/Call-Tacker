package cz.jagu.calltracker.features.timetracking.callmonitor

data class CallMonitorState(
    val isMonitoring: Boolean = false,
    val telephonyState: Int? = null,
    val isCallOngoing: Boolean = false,
    val isIncomingRinging: Boolean = false,
    val isIncomingRingingDuringActiveCall: Boolean = false,
    val lastIncomingRingingAtMillis: Long? = null,
    val lastCallStartedAtMillis: Long? = null,
    val lastCallEndedAtMillis: Long? = null,
    val lastKnownPhoneNumber: String? = null
)
