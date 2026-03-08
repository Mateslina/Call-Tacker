package cz.cvut.fit.calltracker.core.telecom.events

sealed interface CallEvent {
    data class CallAdded(val phoneNumber: String?, val state: Int) : CallEvent
    data class CallStateChanged(val phoneNumber: String?, val state: Int) : CallEvent
    data class CallRemoved(val phoneNumber: String?) : CallEvent
}