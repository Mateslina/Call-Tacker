package cz.cvut.fit.calltracker.features.timetracking.data

import android.content.Context
import cz.cvut.fit.calltracker.features.timetracking.model.ActiveCallTimeTrackingSession
import cz.cvut.fit.calltracker.features.timetracking.model.PausedTimerSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeTrackingStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun savePausedTimer(snapshot: PausedTimerSnapshot) {
        prefs.edit()
            .putString(KEY_PAUSED_DESCRIPTION, snapshot.description)
            .putBoolean(KEY_PAUSED_BILLABLE, snapshot.billable)
            .putString(KEY_PAUSED_PROJECT_ID, snapshot.projectId)
            .putString(KEY_PAUSED_TAG_IDS, snapshot.tagIds.joinToString(","))
            .apply()
    }

    fun getPausedTimer(): PausedTimerSnapshot? {
        val description = prefs.getString(KEY_PAUSED_DESCRIPTION, null) ?: return null
        val billable = prefs.getBoolean(KEY_PAUSED_BILLABLE, false)
        val projectId = prefs.getString(KEY_PAUSED_PROJECT_ID, null)
        val tagIdsRaw = prefs.getString(KEY_PAUSED_TAG_IDS, null).orEmpty()

        val tagIds = if (tagIdsRaw.isBlank()) {
            emptyList()
        } else {
            tagIdsRaw.split(",").filter { it.isNotBlank() }
        }

        return PausedTimerSnapshot(
            description = description,
            billable = billable,
            projectId = projectId,
            tagIds = tagIds
        )
    }

    fun clearPausedTimer() {
        prefs.edit()
            .remove(KEY_PAUSED_DESCRIPTION)
            .remove(KEY_PAUSED_BILLABLE)
            .remove(KEY_PAUSED_PROJECT_ID)
            .remove(KEY_PAUSED_TAG_IDS)
            .apply()
    }

    fun saveActiveCallSession(session: ActiveCallTimeTrackingSession) {
        prefs.edit()
            .putString(KEY_ACTIVE_CALL_ENTRY_ID, session.timesmithEntryId)
            .putLong(KEY_ACTIVE_CALL_STARTED_AT, session.startedAtMillis)
            .putString(KEY_ACTIVE_CALL_PROJECT_ID, session.projectId)
            .putString(KEY_ACTIVE_CALL_TAG_IDS, session.tagIds.joinToString(","))
            .putBoolean(KEY_ACTIVE_CALL_BILLABLE, session.billable)
            .putString(KEY_ACTIVE_CALL_NUMBER, session.number)
            .putString(KEY_ACTIVE_CALL_LOOKUP_KEY, session.contactLookupKey)
            .putBoolean(
                KEY_ACTIVE_CALL_SHOULD_RESTORE_PAUSED_TIMER,
                session.shouldRestorePausedTimer
            )
            .apply()
    }

    fun getActiveCallSession(): ActiveCallTimeTrackingSession? {
        val id = prefs.getString(KEY_ACTIVE_CALL_ENTRY_ID, null) ?: return null
        val startedAt = prefs.getLong(KEY_ACTIVE_CALL_STARTED_AT, -1L)
        if (startedAt <= 0L) return null

        val projectId = prefs.getString(KEY_ACTIVE_CALL_PROJECT_ID, null)
        val tagIdsRaw = prefs.getString(KEY_ACTIVE_CALL_TAG_IDS, null).orEmpty()
        val tagIds = if (tagIdsRaw.isBlank()) {
            emptyList()
        } else {
            tagIdsRaw.split(",").filter { it.isNotBlank() }
        }
        val billable = prefs.getBoolean(KEY_ACTIVE_CALL_BILLABLE, true)
        val number = prefs.getString(KEY_ACTIVE_CALL_NUMBER, null)
        val contactLookupKey = prefs.getString(KEY_ACTIVE_CALL_LOOKUP_KEY, null)
        val shouldRestorePausedTimer = prefs.getBoolean(
            KEY_ACTIVE_CALL_SHOULD_RESTORE_PAUSED_TIMER,
            false
        )

        return ActiveCallTimeTrackingSession(
            timesmithEntryId = id,
            startedAtMillis = startedAt,
            projectId = projectId,
            tagIds = tagIds,
            billable = billable,
            number = number,
            contactLookupKey = contactLookupKey,
            shouldRestorePausedTimer = shouldRestorePausedTimer
        )
    }

    fun updateActiveCallSessionAssignment(
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean
    ) {
        val activeSession = getActiveCallSession() ?: return

        saveActiveCallSession(
            activeSession.copy(
                projectId = projectId,
                tagIds = tagIds.filter { it.isNotBlank() }.distinct(),
                billable = billable
            )
        )
    }

    fun clearActiveCallSession() {
        prefs.edit()
            .remove(KEY_ACTIVE_CALL_ENTRY_ID)
            .remove(KEY_ACTIVE_CALL_STARTED_AT)
            .remove(KEY_ACTIVE_CALL_PROJECT_ID)
            .remove(KEY_ACTIVE_CALL_TAG_IDS)
            .remove(KEY_ACTIVE_CALL_BILLABLE)
            .remove(KEY_ACTIVE_CALL_NUMBER)
            .remove(KEY_ACTIVE_CALL_LOOKUP_KEY)
            .remove(KEY_ACTIVE_CALL_SHOULD_RESTORE_PAUSED_TIMER)
            .apply()
    }

    data class LastCallContext(
        val number: String?,
        val contactLookupKey: String?
    )

    fun saveLastCallContext(context: LastCallContext) {
        prefs.edit()
            .putString(KEY_LAST_CALL_NUMBER, context.number)
            .putString(KEY_LAST_CALL_LOOKUP_KEY, context.contactLookupKey)
            .apply()
    }

    fun getLastCallContext(): LastCallContext? {
        val number = prefs.getString(KEY_LAST_CALL_NUMBER, null)
        val lookupKey = prefs.getString(KEY_LAST_CALL_LOOKUP_KEY, null)

        if (number == null && lookupKey == null) return null

        return LastCallContext(
            number = number,
            contactLookupKey = lookupKey
        )
    }

    fun clearLastCallContext() {
        prefs.edit()
            .remove(KEY_LAST_CALL_NUMBER)
            .remove(KEY_LAST_CALL_LOOKUP_KEY)
            .apply()
    }

    data class CallEntryContext(
        val number: String?,
        val contactLookupKey: String?
    )

    fun saveCallEntryContext(
        entryId: String,
        context: CallEntryContext
    ) {
        prefs.edit()
            .putString(callEntryNumberKey(entryId), context.number)
            .putString(callEntryLookupKey(entryId), context.contactLookupKey)
            .apply()
    }

    fun getCallEntryContext(entryId: String): CallEntryContext? {
        val number = prefs.getString(callEntryNumberKey(entryId), null)
        val lookupKey = prefs.getString(callEntryLookupKey(entryId), null)

        if (number == null && lookupKey == null) return null

        return CallEntryContext(
            number = number,
            contactLookupKey = lookupKey
        )
    }

    fun clearCallEntryContext(entryId: String) {
        prefs.edit()
            .remove(callEntryNumberKey(entryId))
            .remove(callEntryLookupKey(entryId))
            .apply()
    }

    private fun callEntryNumberKey(entryId: String): String = "call_entry_number.$entryId"
    private fun callEntryLookupKey(entryId: String): String = "call_entry_lookup_key.$entryId"

    companion object {
        private const val PREFS_NAME = "call_time_tracking_prefs"

        private const val KEY_PAUSED_DESCRIPTION = "paused_description"
        private const val KEY_PAUSED_BILLABLE = "paused_billable"
        private const val KEY_PAUSED_PROJECT_ID = "paused_project_id"
        private const val KEY_PAUSED_TAG_IDS = "paused_tag_ids"

        private const val KEY_ACTIVE_CALL_ENTRY_ID = "active_call_entry_id"
        private const val KEY_ACTIVE_CALL_STARTED_AT = "active_call_started_at"
        private const val KEY_ACTIVE_CALL_PROJECT_ID = "active_call_project_id"
        private const val KEY_ACTIVE_CALL_TAG_IDS = "active_call_tag_ids"
        private const val KEY_ACTIVE_CALL_BILLABLE = "active_call_billable"
        private const val KEY_ACTIVE_CALL_NUMBER = "active_call_number"
        private const val KEY_ACTIVE_CALL_LOOKUP_KEY = "active_call_lookup_key"
        private const val KEY_ACTIVE_CALL_SHOULD_RESTORE_PAUSED_TIMER =
            "active_call_should_restore_paused_timer"

        private const val KEY_LAST_CALL_NUMBER = "last_call_number"
        private const val KEY_LAST_CALL_LOOKUP_KEY = "last_call_lookup_key"
    }
}
