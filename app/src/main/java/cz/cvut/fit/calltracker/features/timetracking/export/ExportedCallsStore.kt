package cz.cvut.fit.calltracker.features.timetracking.export

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportedCallsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun markExported(callLogId: String, timeEntryId: String) {
        if (callLogId.isBlank()) return
        prefs.edit()
            .putString(exportKey(callLogId), timeEntryId)
            .apply()
    }

    fun markExported(entries: Map<String, String>) {
        if (entries.isEmpty()) return

        val editor = prefs.edit()
        entries.forEach { (callLogId, timeEntryId) ->
            if (callLogId.isNotBlank()) {
                editor.putString(exportKey(callLogId), timeEntryId)
            }
        }
        editor.apply()
    }

    fun isExported(callLogId: String): Boolean {
        if (callLogId.isBlank()) return false
        return prefs.contains(exportKey(callLogId))
    }

    fun getExportedTimeEntryId(callLogId: String): String? {
        if (callLogId.isBlank()) return null
        return prefs.getString(exportKey(callLogId), null)
    }

    fun getExportedCallLogIds(): Set<String> {
        return prefs.all.keys
            .filter { it.startsWith(KEY_PREFIX) }
            .map { it.removePrefix(KEY_PREFIX) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun unmarkExported(callLogId: String) {
        if (callLogId.isBlank()) return
        prefs.edit()
            .remove(exportKey(callLogId))
            .apply()
    }

    fun unmarkExportedByTimeEntryIds(timeEntryIds: Collection<String>) {
        val ids = timeEntryIds
            .filter { it.isNotBlank() }
            .toSet()

        if (ids.isEmpty()) return

        val editor = prefs.edit()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_PREFIX) && value is String && value in ids) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    private fun exportKey(callLogId: String): String = "$KEY_PREFIX$callLogId"

    private companion object {
        private const val PREFS_NAME = "exported_calls_store"
        private const val KEY_PREFIX = "exported_"
    }
}