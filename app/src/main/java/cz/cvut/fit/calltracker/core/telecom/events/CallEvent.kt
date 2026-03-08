package cz.cvut.fit.calltracker.core.telecom.events

import cz.cvut.fit.calltracker.core.telecom.session.CallStatus

sealed interface CallEvent {

    data class CallAdded(
        val number: String?,
        val status: CallStatus
    ) : CallEvent

    data class CallStateChanged(
        val number: String?,
        val status: CallStatus
    ) : CallEvent

    data object CallRemoved : CallEvent
}