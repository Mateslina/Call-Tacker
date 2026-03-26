package cz.cvut.fit.calltracker.core.navigation

import android.net.Uri
import android.os.Bundle
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import org.json.JSONArray
import org.json.JSONObject

sealed class Route(val route: String) {

    data object Recents : Route("recents")

    data object TimeEntries : Route("time_entries")

    data object TimeEntryEdit : Route("time_entry_edit/{entryId}") {
        const val ARG_ENTRY_ID = "entryId"

        fun create(entryId: String): String {
            return "time_entry_edit/${Uri.encode(entryId)}"
        }
    }

    data object TimeTrackingSettings : Route("time_tracking_settings")

    data object TimesmithAuth : Route(
        "timesmith_auth?redirect={redirect}"
    ) {
        const val ARG_REDIRECT = "redirect"

        fun create(
            redirect: String? = null
        ): String {
            val encodedRedirect = Uri.encode(redirect.orEmpty())
            return "timesmith_auth?$ARG_REDIRECT=$encodedRedirect"
        }
    }

    data object TimesmithCallExport : Route(
        "timesmith_call_export?" +
                "callsPayload={callsPayload}" +
                "&callLogId={callLogId}" +
                "&number={number}" +
                "&displayName={displayName}" +
                "&dateMillis={dateMillis}" +
                "&durationSeconds={durationSeconds}"
    ) {
        const val ARG_CALLS_PAYLOAD = "callsPayload"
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
                append("$ARG_CALLS_PAYLOAD=")
                append("&$ARG_CALL_LOG_ID=${Uri.encode(callLogId)}")
                append("&$ARG_NUMBER=${Uri.encode(number)}")
                append("&$ARG_DISPLAY_NAME=${Uri.encode(displayName.orEmpty())}")
                append("&$ARG_DATE_MILLIS=$dateMillis")
                append("&$ARG_DURATION_SECONDS=$durationSeconds")
            }
        }

        fun create(entries: List<CallLogEntry>): String {
            if (entries.isEmpty()) {
                return create(
                    callLogId = "",
                    number = "",
                    displayName = null,
                    dateMillis = 0L,
                    durationSeconds = 0L
                )
            }

            if (entries.size == 1) {
                val entry = entries.first()
                return create(
                    callLogId = entry.id,
                    number = entry.number,
                    displayName = entry.displayName,
                    dateMillis = entry.dateMillis,
                    durationSeconds = entry.durationSeconds
                )
            }

            val payload = JSONArray().apply {
                entries.forEach { entry ->
                    put(
                        JSONObject().apply {
                            put(ARG_CALL_LOG_ID, entry.id)
                            put(ARG_NUMBER, entry.number)
                            put(ARG_DISPLAY_NAME, entry.displayName.orEmpty())
                            put(ARG_DATE_MILLIS, entry.dateMillis)
                            put(ARG_DURATION_SECONDS, entry.durationSeconds)
                        }
                    )
                }
            }.toString()

            return buildString {
                append("timesmith_call_export?")
                append("$ARG_CALLS_PAYLOAD=${Uri.encode(payload)}")
                append("&$ARG_CALL_LOG_ID=")
                append("&$ARG_NUMBER=")
                append("&$ARG_DISPLAY_NAME=")
                append("&$ARG_DATE_MILLIS=0")
                append("&$ARG_DURATION_SECONDS=0")
            }
        }

        fun createFromArguments(arguments: Bundle?): String {
            val callsPayload = arguments?.getString(ARG_CALLS_PAYLOAD).orEmpty()
            val callLogId = arguments?.getString(ARG_CALL_LOG_ID).orEmpty()
            val number = arguments?.getString(ARG_NUMBER).orEmpty()
            val displayName = arguments?.getString(ARG_DISPLAY_NAME).orEmpty()
            val dateMillis = arguments?.getLong(ARG_DATE_MILLIS) ?: 0L
            val durationSeconds = arguments?.getLong(ARG_DURATION_SECONDS) ?: 0L

            return buildString {
                append("timesmith_call_export?")
                append("$ARG_CALLS_PAYLOAD=${Uri.encode(callsPayload)}")
                append("&$ARG_CALL_LOG_ID=${Uri.encode(callLogId)}")
                append("&$ARG_NUMBER=${Uri.encode(number)}")
                append("&$ARG_DISPLAY_NAME=${Uri.encode(displayName)}")
                append("&$ARG_DATE_MILLIS=$dateMillis")
                append("&$ARG_DURATION_SECONDS=$durationSeconds")
            }
        }
    }
}