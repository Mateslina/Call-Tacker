package cz.cvut.fit.calltracker.features.recents.domain.model

import android.provider.CallLog

fun CallLogEntry.isDisplayableRecentCall(): Boolean {
    return (type == CallLog.Calls.INCOMING_TYPE ||
            type == CallLog.Calls.OUTGOING_TYPE) &&
            durationSeconds >= 1
}

fun CallLogEntry.isIncoming(): Boolean {
    return type == CallLog.Calls.INCOMING_TYPE
}

fun CallLogEntry.isOutgoing(): Boolean {
    return type == CallLog.Calls.OUTGOING_TYPE
}