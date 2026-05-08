package cz.jagu.calltracker.features.timetracking.matcher

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.features.timetracking.integration.IntegrationAssignmentMerger
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberMappingStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveNumberMapping(mapping: PhoneNumberMapping) {
        val normalizedNumber = mapping.normalizedNumber ?: return

        saveInternal(
            prefix = numberPrefix(normalizedNumber),
            mapping = mapping
        )
    }

    fun saveContactMapping(mapping: PhoneNumberMapping) {
        val lookupKey = mapping.contactLookupKey ?: return

        saveInternal(
            prefix = contactPrefix(lookupKey),
            mapping = mapping
        )
    }

    fun getNumberMapping(normalizedNumber: String?): PhoneNumberMapping? {
        if (normalizedNumber.isNullOrBlank()) return null

        return readInternal(
            prefix = numberPrefix(normalizedNumber),
            fallbackNormalizedNumber = normalizedNumber,
            fallbackLookupKey = null
        )
    }

    fun getContactMapping(contactLookupKey: String?): PhoneNumberMapping? {
        if (contactLookupKey.isNullOrBlank()) return null

        return readInternal(
            prefix = contactPrefix(contactLookupKey),
            fallbackNormalizedNumber = null,
            fallbackLookupKey = contactLookupKey
        )
    }

    private fun saveInternal(
        prefix: String,
        mapping: PhoneNumberMapping
    ) {
        val suppressIntegrationAutoMapping = mapping.suppressIntegrationAutoMapping &&
                mapping.integrationAssignments.none { it.isValid }

        prefs.edit()
            .putString("${prefix}project", mapping.projectId)
            .putString("${prefix}tags", mapping.tagIds.joinToString(","))
            .putBoolean("${prefix}billable", mapping.billable)
            .putString("${prefix}number", mapping.normalizedNumber)
            .putString("${prefix}lookupKey", mapping.contactLookupKey)
            .putBoolean("${prefix}suppressIntegrationAutoMapping", suppressIntegrationAutoMapping)
            .putString(
                "${prefix}integrationAssignments",
                encodeIntegrationAssignments(
                    if (suppressIntegrationAutoMapping) emptyList() else mapping.integrationAssignments
                )
            )
            .apply()
    }

    private fun readInternal(
        prefix: String,
        fallbackNormalizedNumber: String?,
        fallbackLookupKey: String?
    ): PhoneNumberMapping? {
        val project = prefs.getString("${prefix}project", null)
        val tagsRaw = prefs.getString("${prefix}tags", null)
        val hasBillable = prefs.contains("${prefix}billable")
        val integrationsRaw = prefs.getString("${prefix}integrationAssignments", null)
        val hasSuppressFlag = prefs.contains("${prefix}suppressIntegrationAutoMapping")

        if (
            project == null &&
            tagsRaw == null &&
            !hasBillable &&
            integrationsRaw.isNullOrBlank() &&
            !hasSuppressFlag
        ) {
            return null
        }

        val tagIds = tagsRaw
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?: emptyList()

        val billable = prefs.getBoolean("${prefix}billable", true)
        val storedNumber = prefs.getString("${prefix}number", null)
        val storedLookupKey = prefs.getString("${prefix}lookupKey", null)
        val suppressIntegrationAutoMapping = prefs.getBoolean(
            "${prefix}suppressIntegrationAutoMapping",
            false
        )

        return PhoneNumberMapping(
            normalizedNumber = storedNumber ?: fallbackNormalizedNumber,
            contactLookupKey = storedLookupKey ?: fallbackLookupKey,
            projectId = project,
            tagIds = tagIds,
            billable = billable,
            integrationAssignments = if (suppressIntegrationAutoMapping) {
                emptyList()
            } else {
                decodeIntegrationAssignments(integrationsRaw)
            },
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )
    }

    private fun encodeIntegrationAssignments(
        assignments: List<TimeEntryIntegrationAssignment>
    ): String {
        return gson.toJson(
            IntegrationAssignmentMerger.collapseCurrentBatch(assignments)
        )
    }

    private fun decodeIntegrationAssignments(
        raw: String?
    ): List<TimeEntryIntegrationAssignment> {
        if (raw.isNullOrBlank()) return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimeEntryIntegrationAssignment>>() {}.type

            gson.fromJson<List<TimeEntryIntegrationAssignment>>(raw, type)
                .orEmpty()
                .let(IntegrationAssignmentMerger::collapseCurrentBatch)
        }.getOrDefault(emptyList())
    }

    private fun numberPrefix(normalizedNumber: String): String {
        return "number.$normalizedNumber."
    }

    private fun contactPrefix(lookupKey: String): String {
        return "contact.$lookupKey."
    }

    companion object {
        private const val PREFS_NAME = "phone_number_mapping_prefs"
    }
}