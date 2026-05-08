package cz.jagu.calltracker.features.timetracking.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
import cz.jagu.calltracker.features.timetracking.model.PausedTimerSnapshot
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeTrackingStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun savePausedTimer(snapshot: PausedTimerSnapshot) {
        prefs.edit()
            .putString(KEY_PAUSED_DESCRIPTION, snapshot.description)
            .putBoolean(KEY_PAUSED_BILLABLE, snapshot.billable)
            .putString(KEY_PAUSED_PROJECT_ID, snapshot.projectId)
            .putString(KEY_PAUSED_TAG_IDS, snapshot.safeTagIds.joinToString(","))
            .putString(
                KEY_PAUSED_INTEGRATION_ASSIGNMENTS,
                encodeIntegrationAssignments(snapshot.safeIntegrationAssignments)
            )
            .apply()
    }

    fun getPausedTimer(): PausedTimerSnapshot? {
        val description = prefs.getString(KEY_PAUSED_DESCRIPTION, null) ?: return null
        val billable = prefs.getBoolean(KEY_PAUSED_BILLABLE, false)
        val projectId = prefs.getString(KEY_PAUSED_PROJECT_ID, null)
        val tagIdsRaw = prefs.getString(KEY_PAUSED_TAG_IDS, null).orEmpty()
        val integrationsRaw = prefs.getString(KEY_PAUSED_INTEGRATION_ASSIGNMENTS, null)

        val tagIds = decodeCsvIds(tagIdsRaw)

        return PausedTimerSnapshot(
            description = description,
            billable = billable,
            projectId = projectId,
            tagIds = tagIds,
            integrationAssignments = decodeIntegrationAssignments(integrationsRaw)
        )
    }

    fun clearPausedTimer() {
        prefs.edit()
            .remove(KEY_PAUSED_DESCRIPTION)
            .remove(KEY_PAUSED_BILLABLE)
            .remove(KEY_PAUSED_PROJECT_ID)
            .remove(KEY_PAUSED_TAG_IDS)
            .remove(KEY_PAUSED_INTEGRATION_ASSIGNMENTS)
            .apply()
    }

    fun saveActiveCallSession(session: ActiveCallTimeTrackingSession) {
        prefs.edit()
            .putString(KEY_ACTIVE_ENTRY_ID, session.timesmithEntryId)
            .putLong(KEY_ACTIVE_STARTED_AT, session.startedAtMillis)
            .putString(KEY_ACTIVE_PROJECT_ID, session.projectId)
            .putString(KEY_ACTIVE_TAG_IDS, session.safeTagIds.joinToString(","))
            .putBoolean(KEY_ACTIVE_BILLABLE, session.billable)
            .putString(KEY_ACTIVE_NUMBER, session.number)
            .putString(KEY_ACTIVE_CONTACT_LOOKUP_KEY, session.contactLookupKey)
            .putBoolean(KEY_ACTIVE_SHOULD_RESTORE_PAUSED_TIMER, session.shouldRestorePausedTimer)
            .putBoolean(KEY_ACTIVE_SUPPRESS_INTEGRATION_AUTO_MAPPING, session.suppressIntegrationAutoMapping)
            .putString(
                KEY_ACTIVE_INTEGRATION_ASSIGNMENTS,
                encodeIntegrationAssignments(
                    if (session.suppressIntegrationAutoMapping) emptyList() else session.safeIntegrationAssignments
                )
            )
            .apply()
    }

    fun getActiveCallSession(): ActiveCallTimeTrackingSession? {
        val entryId = prefs.getString(KEY_ACTIVE_ENTRY_ID, null) ?: return null
        val startedAtMillis = prefs.getLong(KEY_ACTIVE_STARTED_AT, 0L)
        if (startedAtMillis <= 0L) return null

        val projectId = prefs.getString(KEY_ACTIVE_PROJECT_ID, null)
        val tagIdsRaw = prefs.getString(KEY_ACTIVE_TAG_IDS, null).orEmpty()
        val billable = prefs.getBoolean(KEY_ACTIVE_BILLABLE, true)
        val number = prefs.getString(KEY_ACTIVE_NUMBER, null)
        val contactLookupKey = prefs.getString(KEY_ACTIVE_CONTACT_LOOKUP_KEY, null)
        val shouldRestorePausedTimer =
            prefs.getBoolean(KEY_ACTIVE_SHOULD_RESTORE_PAUSED_TIMER, false)
        val integrationsRaw = prefs.getString(KEY_ACTIVE_INTEGRATION_ASSIGNMENTS, null)
        val suppressIntegrationAutoMapping = prefs.getBoolean(
            KEY_ACTIVE_SUPPRESS_INTEGRATION_AUTO_MAPPING,
            false
        )

        return ActiveCallTimeTrackingSession(
            timesmithEntryId = entryId,
            startedAtMillis = startedAtMillis,
            projectId = projectId,
            tagIds = decodeCsvIds(tagIdsRaw),
            billable = billable,
            number = number,
            contactLookupKey = contactLookupKey,
            shouldRestorePausedTimer = shouldRestorePausedTimer,
            integrationAssignments = if (suppressIntegrationAutoMapping) {
                emptyList()
            } else {
                decodeIntegrationAssignments(integrationsRaw)
            },
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )
    }

    fun updateActiveCallSessionAssignment(
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
        suppressIntegrationAutoMapping: Boolean = false
    ) {
        val current = getActiveCallSession() ?: return

        saveActiveCallSession(
            current.copy(
                projectId = projectId,
                tagIds = tagIds.filter { it.isNotBlank() }.distinct(),
                billable = billable,
                integrationAssignments = if (suppressIntegrationAutoMapping) {
                    emptyList()
                } else {
                    integrationAssignments
                        .filter { it.isValid }
                        .distinctBy { it.dedupeKey() }
                },
                suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
            )
        )
    }

    fun clearActiveCallSession() {
        prefs.edit()
            .remove(KEY_ACTIVE_ENTRY_ID)
            .remove(KEY_ACTIVE_STARTED_AT)
            .remove(KEY_ACTIVE_PROJECT_ID)
            .remove(KEY_ACTIVE_TAG_IDS)
            .remove(KEY_ACTIVE_BILLABLE)
            .remove(KEY_ACTIVE_NUMBER)
            .remove(KEY_ACTIVE_CONTACT_LOOKUP_KEY)
            .remove(KEY_ACTIVE_SHOULD_RESTORE_PAUSED_TIMER)
            .remove(KEY_ACTIVE_SUPPRESS_INTEGRATION_AUTO_MAPPING)
            .remove(KEY_ACTIVE_INTEGRATION_ASSIGNMENTS)
            .apply()
    }

    fun saveLastCallContext(context: LastCallContext) {
        prefs.edit()
            .putString(KEY_LAST_CALL_NUMBER, context.number)
            .putString(KEY_LAST_CALL_CONTACT_LOOKUP_KEY, context.contactLookupKey)
            .apply()
    }

    fun getLastCallContext(): LastCallContext? {
        val number = prefs.getString(KEY_LAST_CALL_NUMBER, null)
        val lookupKey = prefs.getString(KEY_LAST_CALL_CONTACT_LOOKUP_KEY, null)

        if (number.isNullOrBlank() && lookupKey.isNullOrBlank()) {
            return null
        }

        return LastCallContext(
            number = number,
            contactLookupKey = lookupKey
        )
    }

    fun clearLastCallContext() {
        prefs.edit()
            .remove(KEY_LAST_CALL_NUMBER)
            .remove(KEY_LAST_CALL_CONTACT_LOOKUP_KEY)
            .apply()
    }

    fun saveCallEntryContext(
        entryId: String,
        context: CallEntryContext
    ) {
        val safeEntryId = entryId.trim()
        if (safeEntryId.isBlank()) return

        val prefix = callEntryContextPrefix(safeEntryId)

        prefs.edit()
            .putString("${prefix}number", context.number)
            .putString("${prefix}lookupKey", context.contactLookupKey)
            .apply()
    }

    fun getCallEntryContext(entryId: String): CallEntryContext? {
        val safeEntryId = entryId.trim()
        if (safeEntryId.isBlank()) return null

        val prefix = callEntryContextPrefix(safeEntryId)
        val number = prefs.getString("${prefix}number", null)
        val lookupKey = prefs.getString("${prefix}lookupKey", null)

        if (number.isNullOrBlank() && lookupKey.isNullOrBlank()) {
            return null
        }

        return CallEntryContext(
            number = number,
            contactLookupKey = lookupKey
        )
    }

    fun clearCallEntryContext(entryId: String) {
        val safeEntryId = entryId.trim()
        if (safeEntryId.isBlank()) return

        val prefix = callEntryContextPrefix(safeEntryId)

        prefs.edit()
            .remove("${prefix}number")
            .remove("${prefix}lookupKey")
            .apply()
    }

    private fun decodeCsvIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()

        return raw
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun encodeIntegrationAssignments(
        assignments: List<TimeEntryIntegrationAssignment>
    ): String {
        val cleaned = assignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }

        return gson.toJson(cleaned)
    }

    private fun decodeIntegrationAssignments(
        raw: String?
    ): List<TimeEntryIntegrationAssignment> {
        if (raw.isNullOrBlank()) return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimeEntryIntegrationAssignment>>() {}.type

            gson.fromJson<List<TimeEntryIntegrationAssignment>>(raw, type)
                .orEmpty()
                .filter { it.isValid }
                .distinctBy { it.dedupeKey() }
        }.getOrDefault(emptyList())
    }

    private fun callEntryContextPrefix(entryId: String): String {
        return "$KEY_CALL_ENTRY_CONTEXT_PREFIX$entryId."
    }

    data class LastCallContext(
        val number: String?,
        val contactLookupKey: String?
    )

    data class CallEntryContext(
        val number: String?,
        val contactLookupKey: String?
    )

    companion object {
        private const val PREFS_NAME = "call_time_tracking_prefs"

        private const val KEY_PAUSED_DESCRIPTION = "paused.description"
        private const val KEY_PAUSED_BILLABLE = "paused.billable"
        private const val KEY_PAUSED_PROJECT_ID = "paused.projectId"
        private const val KEY_PAUSED_TAG_IDS = "paused.tagIds"
        private const val KEY_PAUSED_INTEGRATION_ASSIGNMENTS = "paused.integrationAssignments"

        private const val KEY_ACTIVE_ENTRY_ID = "active.entryId"
        private const val KEY_ACTIVE_STARTED_AT = "active.startedAtMillis"
        private const val KEY_ACTIVE_PROJECT_ID = "active.projectId"
        private const val KEY_ACTIVE_TAG_IDS = "active.tagIds"
        private const val KEY_ACTIVE_BILLABLE = "active.billable"
        private const val KEY_ACTIVE_NUMBER = "active.number"
        private const val KEY_ACTIVE_CONTACT_LOOKUP_KEY = "active.contactLookupKey"
        private const val KEY_ACTIVE_SHOULD_RESTORE_PAUSED_TIMER =
            "active.shouldRestorePausedTimer"
        private const val KEY_ACTIVE_SUPPRESS_INTEGRATION_AUTO_MAPPING =
            "active.suppressIntegrationAutoMapping"
        private const val KEY_ACTIVE_INTEGRATION_ASSIGNMENTS =
            "active.integrationAssignments"

        private const val KEY_LAST_CALL_NUMBER = "lastCall.number"
        private const val KEY_LAST_CALL_CONTACT_LOOKUP_KEY = "lastCall.contactLookupKey"

        private const val KEY_CALL_ENTRY_CONTEXT_PREFIX = "callEntryContext."
    }
}