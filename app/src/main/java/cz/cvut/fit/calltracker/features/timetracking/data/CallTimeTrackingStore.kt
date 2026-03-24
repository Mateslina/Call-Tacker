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
            .apply()
    }

    fun getActiveCallSession(): ActiveCallTimeTrackingSession? {
        val id = prefs.getString(KEY_ACTIVE_CALL_ENTRY_ID, null) ?: return null
        val startedAt = prefs.getLong(KEY_ACTIVE_CALL_STARTED_AT, -1L)
        if (startedAt <= 0L) return null

        return ActiveCallTimeTrackingSession(
            timesmithEntryId = id,
            startedAtMillis = startedAt
        )
    }

    fun clearActiveCallSession() {
        prefs.edit()
            .remove(KEY_ACTIVE_CALL_ENTRY_ID)
            .remove(KEY_ACTIVE_CALL_STARTED_AT)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "call_time_tracking_prefs"

        private const val KEY_PAUSED_DESCRIPTION = "paused_description"
        private const val KEY_PAUSED_BILLABLE = "paused_billable"
        private const val KEY_PAUSED_PROJECT_ID = "paused_project_id"
        private const val KEY_PAUSED_TAG_IDS = "paused_tag_ids"

        private const val KEY_ACTIVE_CALL_ENTRY_ID = "active_call_entry_id"
        private const val KEY_ACTIVE_CALL_STARTED_AT = "active_call_started_at"
    }
}