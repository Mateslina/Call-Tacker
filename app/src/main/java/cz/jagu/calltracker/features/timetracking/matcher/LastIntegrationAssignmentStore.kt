package cz.jagu.calltracker.features.timetracking.matcher

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.features.timetracking.integration.IntegrationAssignmentMerger
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LastIntegrationAssignmentStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveForContext(
        normalizedNumber: String?,
        contactLookupKey: String?,
        assignments: List<TimeEntryIntegrationAssignment>
    ) {
        val cleaned = IntegrationAssignmentMerger.collapseCurrentBatch(assignments)

        if (!contactLookupKey.isNullOrBlank()) {
            saveInternal(
                key = contactKey(contactLookupKey),
                assignments = cleaned
            )
        }

        if (!normalizedNumber.isNullOrBlank()) {
            saveInternal(
                key = numberKey(normalizedNumber),
                assignments = cleaned
            )
        }
    }

    fun getForContext(
        normalizedNumber: String?,
        contactLookupKey: String?
    ): List<TimeEntryIntegrationAssignment> {
        val contactAssignments = if (!contactLookupKey.isNullOrBlank()) {
            readInternal(contactKey(contactLookupKey))
        } else {
            emptyList()
        }

        if (contactAssignments.isNotEmpty()) {
            return contactAssignments
        }

        return if (!normalizedNumber.isNullOrBlank()) {
            readInternal(numberKey(normalizedNumber))
        } else {
            emptyList()
        }
    }

    fun clearForContext(
        normalizedNumber: String?,
        contactLookupKey: String?
    ) {
        val editor = prefs.edit()

        if (!contactLookupKey.isNullOrBlank()) {
            editor.remove(contactKey(contactLookupKey))
        }

        if (!normalizedNumber.isNullOrBlank()) {
            editor.remove(numberKey(normalizedNumber))
        }

        editor.apply()
    }

    private fun saveInternal(
        key: String,
        assignments: List<TimeEntryIntegrationAssignment>
    ) {
        val cleaned = IntegrationAssignmentMerger.collapseCurrentBatch(assignments)

        if (cleaned.isEmpty()) {
            prefs.edit()
                .remove(key)
                .apply()

            Log.d(
                TAG,
                "Cleared last integration assignments: key=$key"
            )
            return
        }

        /*
         * Do not preserve old issue links here.
         *
         * This store represents the latest known Timesmith integration state for
         * a phone/contact. If the latest state is project, it must replace a
         * previously remembered issue.
         */
        prefs.edit()
            .putString(key, gson.toJson(cleaned))
            .apply()

        Log.d(
            TAG,
            "Saved last integration assignments: key=$key, count=${cleaned.size}, " +
                    "items=${cleaned.joinToString { assignment ->
                        "${assignment.linkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                    }}"
        )
    }

    private fun readInternal(
        key: String
    ): List<TimeEntryIntegrationAssignment> {
        val raw = prefs.getString(key, null) ?: return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimeEntryIntegrationAssignment>>() {}.type

            gson.fromJson<List<TimeEntryIntegrationAssignment>>(raw, type)
                .orEmpty()
                .let(IntegrationAssignmentMerger::collapseCurrentBatch)
        }.getOrDefault(emptyList())
    }

    private fun numberKey(normalizedNumber: String): String {
        return "number.$normalizedNumber.assignments"
    }

    private fun contactKey(contactLookupKey: String): String {
        return "contact.$contactLookupKey.assignments"
    }

    private companion object {
        private const val TAG = "LastIntegrationStore"
        private const val PREFS_NAME = "last_integration_assignment_prefs"
    }
}