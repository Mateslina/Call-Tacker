package cz.cvut.fit.calltracker.features.recents.presentation

import android.provider.CallLog

enum class RecentsFilter(
    val label: String
) {
    ALL("All"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed"),
    REJECTED("Rejected"),
    BLOCKED("Blocked"),
    VOICEMAIL("Voicemail"),
    OTHER("Other");

    fun matches(callType: Int): Boolean {
        return when (this) {
            ALL -> true
            INCOMING -> callType == CallLog.Calls.INCOMING_TYPE
            OUTGOING -> callType == CallLog.Calls.OUTGOING_TYPE
            MISSED -> callType == CallLog.Calls.MISSED_TYPE
            REJECTED -> callType == CallLog.Calls.REJECTED_TYPE
            BLOCKED -> callType == CallLog.Calls.BLOCKED_TYPE
            VOICEMAIL -> callType == CallLog.Calls.VOICEMAIL_TYPE
            OTHER -> callType !in setOf(
                CallLog.Calls.INCOMING_TYPE,
                CallLog.Calls.OUTGOING_TYPE,
                CallLog.Calls.MISSED_TYPE,
                CallLog.Calls.REJECTED_TYPE,
                CallLog.Calls.BLOCKED_TYPE,
                CallLog.Calls.VOICEMAIL_TYPE
            )
        }
    }
}