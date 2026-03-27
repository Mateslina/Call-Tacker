package cz.cvut.fit.calltracker.core.timesmith.local

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimesmithPendingExportJson @Inject constructor(
    private val gson: Gson
) {
    fun encodeTagIds(tagIds: List<String>): String {
        return gson.toJson(tagIds.distinct())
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
}