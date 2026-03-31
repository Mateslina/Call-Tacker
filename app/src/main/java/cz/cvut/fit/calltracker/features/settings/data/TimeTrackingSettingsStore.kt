package cz.cvut.fit.calltracker.features.settings.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import cz.cvut.fit.calltracker.features.settings.domain.AppThemeMode
import cz.cvut.fit.calltracker.features.settings.domain.TimeEntryTitleMode

@Singleton
class TimeTrackingSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs: SharedPreferences by lazy {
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
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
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

    fun observeAutomaticCallSyncEnabled(): Flow<Boolean> {
        return observePreference { isAutomaticCallSyncEnabled() }
    }

    fun setAutomaticCallTrackingEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_AUTOMATIC_CALL_TRACKING_ENABLED, enabled)
            .apply()
    }

    fun isAutomaticCallTrackingEnabled(): Boolean {
        return prefs.getBoolean(KEY_AUTOMATIC_CALL_TRACKING_ENABLED, true)
    }

    fun observeAutomaticCallTrackingEnabled(): Flow<Boolean> {
        return observePreference { isAutomaticCallTrackingEnabled() }
    }

    fun setBatteryOptimizationPromptCompleted(completed: Boolean) {
        prefs.edit()
            .putBoolean(KEY_BATTERY_OPTIMIZATION_PROMPT_COMPLETED, completed)
            .apply()
    }

    fun isBatteryOptimizationPromptCompleted(): Boolean {
        return prefs.getBoolean(KEY_BATTERY_OPTIMIZATION_PROMPT_COMPLETED, false)
    }

    fun setBatteryOptimizationManuallySkipped(skipped: Boolean) {
        prefs.edit()
            .putBoolean(KEY_BATTERY_OPTIMIZATION_MANUALLY_SKIPPED, skipped)
            .apply()
    }

    fun isBatteryOptimizationManuallySkipped(): Boolean {
        return prefs.getBoolean(KEY_BATTERY_OPTIMIZATION_MANUALLY_SKIPPED, false)
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        prefs.edit()
            .putString(KEY_APP_THEME_MODE, mode.name)
            .apply()
    }

    fun getAppThemeMode(): AppThemeMode {
        val raw = prefs.getString(KEY_APP_THEME_MODE, AppThemeMode.SYSTEM.name)
        return raw?.let { value ->
            AppThemeMode.entries.firstOrNull { it.name == value }
        } ?: AppThemeMode.SYSTEM
    }

    fun observeAppThemeMode(): Flow<AppThemeMode> {
        return observePreference { getAppThemeMode() }
    }

    fun setTimeEntryTitleMode(mode: TimeEntryTitleMode) {
        prefs.edit()
            .putString(KEY_TIME_ENTRY_TITLE_MODE, mode.name)
            .apply()
    }

    fun getTimeEntryTitleMode(): TimeEntryTitleMode {
        val raw = prefs.getString(KEY_TIME_ENTRY_TITLE_MODE, TimeEntryTitleMode.BOTH.name)
        return raw?.let { value ->
            TimeEntryTitleMode.entries.firstOrNull { it.name == value }
        } ?: TimeEntryTitleMode.BOTH
    }

    fun setTimesmithAccount(
        name: String?,
        email: String?
    ) {
        prefs.edit()
            .putString(KEY_TIMESMITH_USER_NAME, name?.trim()?.takeIf { it.isNotBlank() })
            .putString(KEY_TIMESMITH_USER_EMAIL, email?.trim()?.takeIf { it.isNotBlank() })
            .apply()
    }

    fun getTimesmithUserName(): String? {
        return prefs.getString(KEY_TIMESMITH_USER_NAME, null)?.takeIf { it.isNotBlank() }
    }

    fun getTimesmithUserEmail(): String? {
        return prefs.getString(KEY_TIMESMITH_USER_EMAIL, null)?.takeIf { it.isNotBlank() }
    }

    fun clearTimesmithAccount() {
        prefs.edit()
            .remove(KEY_TIMESMITH_USER_NAME)
            .remove(KEY_TIMESMITH_USER_EMAIL)
            .apply()
    }

    private fun <T> observePreference(readValue: () -> T): Flow<T> {
        return callbackFlow {
            trySend(readValue())

            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                trySend(readValue())
            }

            prefs.registerOnSharedPreferenceChangeListener(listener)

            awaitClose {
                prefs.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }.distinctUntilChanged()
    }

    companion object {
        private const val PREFS_NAME = "time_tracking_settings"

        private const val KEY_DEFAULT_PROJECT = "default_project"
        private const val KEY_DEFAULT_TAGS = "default_tags"
        private const val KEY_DEFAULT_BILLABLE = "default_billable"
        private const val KEY_AUTOMATIC_CALL_SYNC_ENABLED = "automatic_call_sync_enabled"
        private const val KEY_AUTOMATIC_CALL_TRACKING_ENABLED = "automatic_call_tracking_enabled"
        private const val KEY_BATTERY_OPTIMIZATION_PROMPT_COMPLETED =
            "battery_optimization_prompt_completed"
        private const val KEY_BATTERY_OPTIMIZATION_MANUALLY_SKIPPED =
            "battery_optimization_manually_skipped"
        private const val KEY_APP_THEME_MODE = "app_theme_mode"
        private const val KEY_TIME_ENTRY_TITLE_MODE = "time_entry_title_mode"
        private const val KEY_TIMESMITH_USER_NAME = "timesmith_user_name"
        private const val KEY_TIMESMITH_USER_EMAIL = "timesmith_user_email"
    }
}