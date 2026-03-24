package cz.cvut.fit.calltracker.features.timetracking.matcher

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberMappingStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveMapping(mapping: PhoneNumberMapping) {
        val key = mapping.normalizedNumber

        prefs.edit()
            .putString("$key.project", mapping.projectId)
            .putString("$key.tags", mapping.tagIds.joinToString(","))
            .putBoolean("$key.billable", mapping.billable)
            .apply()
    }

    fun getMapping(normalizedNumber: String?): PhoneNumberMapping? {
        if (normalizedNumber == null) return null

        val project = prefs.getString("$normalizedNumber.project", null)
        val tagsRaw = prefs.getString("$normalizedNumber.tags", null)
        val billable = prefs.getBoolean("$normalizedNumber.billable", true)

        if (project == null && tagsRaw == null) return null

        val tags = tagsRaw
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        return PhoneNumberMapping(
            normalizedNumber = normalizedNumber,
            projectId = project,
            tagIds = tags,
            billable = billable
        )
    }

    companion object {
        private const val PREFS_NAME = "phone_number_mapping_prefs"
    }
}