package cz.jagu.calltracker.core.timesmith.local

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimesmithPendingExportJson @Inject constructor(
    private val gson: Gson
) {
    fun encodeTagIds(tagIds: List<String>): String {
        return gson.toJson(
            tagIds
                .filter { it.isNotBlank() }
                .distinct()
        )
    }

    fun decodeTagIds(tagIdsJson: String): List<String> {
        return runCatching {
            gson.fromJson<List<String>>(
                tagIdsJson,
                object : TypeToken<List<String>>() {}.type
            )
        }.getOrDefault(emptyList())
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun encodeIntegrationAssignments(
        assignments: List<TimeEntryIntegrationAssignment>
    ): String {
        return gson.toJson(
            assignments
                .filter { it.isValid }
                .distinctBy { it.dedupeKey() }
        )
    }

    fun decodeIntegrationAssignments(
        raw: String?
    ): List<TimeEntryIntegrationAssignment> {
        if (raw.isNullOrBlank()) return emptyList()

        return runCatching {
            gson.fromJson<List<TimeEntryIntegrationAssignment>>(
                raw,
                object : TypeToken<List<TimeEntryIntegrationAssignment>>() {}.type
            )
        }.getOrDefault(emptyList())
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
    }
}