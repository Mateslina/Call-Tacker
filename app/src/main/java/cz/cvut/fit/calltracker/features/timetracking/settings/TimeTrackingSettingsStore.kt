package cz.cvut.fit.calltracker.features.timetracking.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeTrackingSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun setDefaultProject(projectId: String?) {
        prefs.edit()
            .putString(KEY_DEFAULT_PROJECT, projectId)
            .apply()
    }

    fun getDefaultProject(): String? {
        return prefs.getString(KEY_DEFAULT_PROJECT, null)
    }

    fun setDefaultTags(tagIds: List<String>) {
        prefs.edit()
            .putString(KEY_DEFAULT_TAGS, tagIds.joinToString(","))
            .apply()
    }

    fun getDefaultTags(): List<String> {
        val raw = prefs.getString(KEY_DEFAULT_TAGS, null) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    fun setDefaultBillable(billable: Boolean) {
        prefs.edit()
            .putBoolean(KEY_DEFAULT_BILLABLE, billable)
            .apply()
    }

    fun getDefaultBillable(): Boolean {
        return prefs.getBoolean(KEY_DEFAULT_BILLABLE, true)
    }

    fun setAutomaticCallSyncEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_AUTOMATIC_CALL_SYNC_ENABLED, enabled)
            .apply()
    }

    fun isAutomaticCallSyncEnabled(): Boolean {
        return prefs.getBoolean(KEY_AUTOMATIC_CALL_SYNC_ENABLED, true)
    }

    companion object {
        private const val PREFS_NAME = "time_tracking_settings"
        private const val KEY_DEFAULT_PROJECT = "default_project"
        private const val KEY_DEFAULT_TAGS = "default_tags"
        private const val KEY_DEFAULT_BILLABLE = "default_billable"
        private const val KEY_AUTOMATIC_CALL_SYNC_ENABLED = "automatic_call_sync_enabled"
    }
}