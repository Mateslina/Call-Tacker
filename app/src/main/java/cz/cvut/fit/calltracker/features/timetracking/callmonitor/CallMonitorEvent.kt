package cz.cvut.fit.calltracker.features.timetracking.callmonitor

sealed interface CallMonitorEvent {
    data class CallStarted(
        val startedAtMillis: Long,
        val number: String?
    ) : CallMonitorEvent

    data class CallEnded(
        val endedAtMillis: Long
    ) : CallMonitorEvent
}