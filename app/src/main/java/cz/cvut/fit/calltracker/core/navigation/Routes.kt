package cz.cvut.fit.calltracker.core.navigation

import android.net.Uri

sealed class Route(val route: String) {
    data object Dialpad : Route("dialpad")
    data object Recents : Route("recents")
    data object Contacts : Route("contacts")
    data object ContactsSearch : Route("contacts_search")

    data object TimeEntries : Route("time_entries")

    data object TimeEntryEdit : Route("time_entry_edit/{entryId}") {
        const val ARG_ENTRY_ID = "entryId"

        fun create(entryId: String): String {
            return "time_entry_edit/${Uri.encode(entryId)}"
        }
    }

    data object TimeTrackingSettings : Route("time_tracking_settings")
    data object TimesmithAuth : Route("timesmith_auth")

    data object TimesmithCallExport : Route(
        "timesmith_call_export?" +
                "callLogId={callLogId}" +
                "&number={number}" +
                "&displayName={displayName}" +
                "&dateMillis={dateMillis}" +
                "&durationSeconds={durationSeconds}"
    ) {
        const val ARG_CALL_LOG_ID = "callLogId"
        const val ARG_NUMBER = "number"
        const val ARG_DISPLAY_NAME = "displayName"
        const val ARG_DATE_MILLIS = "dateMillis"
        const val ARG_DURATION_SECONDS = "durationSeconds"

        fun create(
            callLogId: String,
            number: String,
            displayName: String?,
            dateMillis: Long,
            durationSeconds: Long
        ): String {
            return buildString {
                append("timesmith_call_export?")
                append("$ARG_CALL_LOG_ID=${Uri.encode(callLogId)}")
                append("&$ARG_NUMBER=${Uri.encode(number)}")
                append("&$ARG_DISPLAY_NAME=${Uri.encode(displayName.orEmpty())}")
                append("&$ARG_DATE_MILLIS=$dateMillis")
                append("&$ARG_DURATION_SECONDS=$durationSeconds")
            }
        }
    }

    data object ContactDetail : Route("contact_detail/{lookupKey}") {
        const val ARG_LOOKUP_KEY = "lookupKey"

        fun create(lookupKey: String): String {
            return "contact_detail/${Uri.encode(lookupKey)}"
        }
    }
}