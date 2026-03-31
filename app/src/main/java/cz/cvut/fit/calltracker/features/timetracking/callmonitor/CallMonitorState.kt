package cz.cvut.fit.calltracker.features.timetracking.callmonitor

data class CallMonitorState(
    val isMonitoring: Boolean = false,
    val telephonyState: Int? = null,
    val isCallOngoing: Boolean = false,
    val lastCallStartedAtMillis: Long? = null,
    val lastCallEndedAtMillis: Long? = null,
    val lastKnownPhoneNumber: String? = null
)