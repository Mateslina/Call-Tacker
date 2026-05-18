package cz.jagu.calltracker.features.timetracking.callmonitor

sealed interface CallMonitorEvent {
    data class CallStarted(
        val startedAtMillis: Long,
        val number: String?,
        val wasIncomingAcceptedDuringActiveCall: Boolean = false
    ) : CallMonitorEvent

    data class IncomingRinging(
        val ringingAtMillis: Long,
        val number: String?,
        val wasAlreadyInCall: Boolean
    ) : CallMonitorEvent

    data class CallEnded(
        val endedAtMillis: Long,
        val expectedActiveEntryId: String? = null,
        val mayRestoreHeldCall: Boolean = false
    ) : CallMonitorEvent
}
