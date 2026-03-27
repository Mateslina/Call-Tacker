package cz.cvut.fit.calltracker.features.timetracking.export

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class ExportedCallsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val exportedCallLogIdsState = MutableStateFlow(readExportedCallLogIds())

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith(KEY_PREFIX)) {
            exportedCallLogIdsState.value = readExportedCallLogIds()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    fun observeExportedCallLogIds(): StateFlow<Set<String>> = exportedCallLogIdsState.asStateFlow()

    fun markExported(callLogId: String, timeEntryId: String) {
        if (callLogId.isBlank() || timeEntryId.isBlank()) return
        prefs.edit()
            .putString(exportKey(callLogId), timeEntryId)
            .apply()
        notifyStateChanged()
    }

    fun markExported(entries: Map<String, String>) {
        if (entries.isEmpty()) return

        val editor = prefs.edit()
        var changed = false

        entries.forEach { (callLogId, timeEntryId) ->
            if (callLogId.isNotBlank() && timeEntryId.isNotBlank()) {
                editor.putString(exportKey(callLogId), timeEntryId)
                changed = true
            }
        }

        if (changed) {
            editor.apply()
            notifyStateChanged()
        }
    }

    fun syncRecentMappings(
        currentMappings: Map<String, String>,
        recentCallLogIds: Collection<String>
    ) {
        val recentIds = recentCallLogIds
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        if (recentIds.isEmpty()) return

        val sanitizedMappings = currentMappings
            .filterKeys { it.isNotBlank() && it in recentIds }
            .filterValues { it.isNotBlank() }

        val editor = prefs.edit()

        recentIds.forEach { callLogId ->
            val mappedEntryId = sanitizedMappings[callLogId]
            if (mappedEntryId == null) {
                editor.remove(exportKey(callLogId))
            } else {
                editor.putString(exportKey(callLogId), mappedEntryId)
            }
        }

        editor.apply()
        notifyStateChanged()
    }

    fun isExported(callLogId: String): Boolean {
        if (callLogId.isBlank()) return false
        return prefs.contains(exportKey(callLogId))
    }

    fun getExportedTimeEntryId(callLogId: String): String? {
        if (callLogId.isBlank()) return null
        return prefs.getString(exportKey(callLogId), null)
    }

    fun getExportedCallLogIds(): Set<String> = readExportedCallLogIds()

    fun unmarkExported(callLogId: String) {
        if (callLogId.isBlank()) return
        prefs.edit()
            .remove(exportKey(callLogId))
            .apply()
        notifyStateChanged()
    }

    fun unmarkExportedByTimeEntryIds(timeEntryIds: Collection<String>) {
        val ids = timeEntryIds
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        if (ids.isEmpty()) return

        val editor = prefs.edit()
        var changed = false

        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_PREFIX) && value is String && value in ids) {
                editor.remove(key)
                changed = true
            }
        }

        if (changed) {
            editor.apply()
            notifyStateChanged()
        }
    }

    private fun readExportedCallLogIds(): Set<String> {
        return prefs.all.keys
            .asSequence()
            .filter { it.startsWith(KEY_PREFIX) }
            .map { it.removePrefix(KEY_PREFIX) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun notifyStateChanged() {
        exportedCallLogIdsState.value = readExportedCallLogIds()
    }

    private fun exportKey(callLogId: String): String = "$KEY_PREFIX$callLogId"

    private companion object {
        private const val PREFS_NAME = "exported_calls_store"
        private const val KEY_PREFIX = "exported_"
    }
}
