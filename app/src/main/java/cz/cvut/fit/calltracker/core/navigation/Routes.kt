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

    data object ContactDetail : Route("contact_detail/{lookupKey}") {
        const val ARG_LOOKUP_KEY = "lookupKey"

        fun create(lookupKey: String): String {
            return "contact_detail/${Uri.encode(lookupKey)}"
        }
    }
}