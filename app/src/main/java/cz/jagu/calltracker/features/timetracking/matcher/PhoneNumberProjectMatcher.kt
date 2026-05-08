package cz.jagu.calltracker.features.timetracking.matcher

import android.util.Log
import cz.jagu.calltracker.features.contacts.domain.ContactsRepository
import cz.jagu.calltracker.features.timetracking.integration.IntegrationAssignmentMerger
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberProjectMatcher @Inject constructor(
    private val store: PhoneNumberMappingStore,
    private val lastIntegrationAssignmentStore: LastIntegrationAssignmentStore,
    private val contactsRepository: ContactsRepository
) {

    suspend fun resolveForNumber(number: String?): PhoneNumberMapping? {
        val normalized = PhoneNumberNormalizer.normalize(number)
        val contactLookupKey = resolveContactLookupKey(number)

        return resolveForContext(
            normalizedNumber = normalized,
            contactLookupKey = contactLookupKey
        )
    }

    fun resolveForContext(
        normalizedNumber: String?,
        contactLookupKey: String?
    ): PhoneNumberMapping? {
        val contactMapping = store.getContactMapping(contactLookupKey)
        val numberMapping = store.getNumberMapping(normalizedNumber)
        val baseMapping = contactMapping ?: numberMapping

        val lastIntegrationAssignments = lastIntegrationAssignmentStore.getForContext(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey
        )

        val result = when {
            baseMapping == null && lastIntegrationAssignments.isEmpty() -> null

            baseMapping == null -> PhoneNumberMapping(
                normalizedNumber = normalizedNumber,
                contactLookupKey = contactLookupKey,
                projectId = null,
                tagIds = emptyList(),
                billable = true,
                integrationAssignments = lastIntegrationAssignments,
                suppressIntegrationAutoMapping = false
            )

            baseMapping.suppressIntegrationAutoMapping -> baseMapping.copy(
                integrationAssignments = emptyList(),
                suppressIntegrationAutoMapping = true
            )

            lastIntegrationAssignments.isEmpty() -> baseMapping

            else -> baseMapping.copy(
                integrationAssignments = IntegrationAssignmentMerger.mergeIncomingWins(
                    existing = baseMapping.integrationAssignments,
                    incoming = lastIntegrationAssignments
                ),
                suppressIntegrationAutoMapping = false
            )
        }

        Log.d(
            TAG,
            "resolveForContext: normalizedNumber=$normalizedNumber, " +
                    "contactLookupKey=$contactLookupKey, " +
                    "projectId=${result?.projectId}, " +
                    "tagIds=${result?.tagIds}, " +
                    "suppressIntegrationAutoMapping=${result?.suppressIntegrationAutoMapping}, " +
                    "integrationAssignments=${result?.integrationAssignments?.joinToString { assignment ->
                        "${assignment.linkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                    }}"
        )

        return result
    }

    suspend fun saveMapping(
        number: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
        suppressIntegrationAutoMapping: Boolean = false
    ) {
        val normalized = PhoneNumberNormalizer.normalize(number)
        val contactLookupKey = resolveContactLookupKey(number)

        saveMappingForContext(
            normalizedNumber = normalized,
            contactLookupKey = contactLookupKey,
            projectId = projectId,
            tagIds = tagIds,
            billable = billable,
            integrationAssignments = integrationAssignments,
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )
    }

    suspend fun rememberLastIntegrationAssignmentsForNumber(
        number: String?,
        assignments: List<TimeEntryIntegrationAssignment>
    ) {
        val normalized = PhoneNumberNormalizer.normalize(number)
        val contactLookupKey = resolveContactLookupKey(number)

        rememberLastIntegrationAssignmentsForContext(
            normalizedNumber = normalized,
            contactLookupKey = contactLookupKey,
            assignments = assignments
        )
    }

    fun rememberLastIntegrationAssignmentsForContext(
        normalizedNumber: String?,
        contactLookupKey: String?,
        assignments: List<TimeEntryIntegrationAssignment>
    ) {
        if (normalizedNumber == null && contactLookupKey == null) return

        val cleanedAssignments = IntegrationAssignmentMerger.collapseCurrentBatch(assignments)

        lastIntegrationAssignmentStore.saveForContext(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey,
            assignments = cleanedAssignments
        )
    }

    fun saveMappingForContext(
        normalizedNumber: String?,
        contactLookupKey: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
        suppressIntegrationAutoMapping: Boolean? = null
    ) {
        if (normalizedNumber == null && contactLookupKey == null) {
            return
        }

        val filteredTagIds = tagIds
            .filter { it.isNotBlank() }
            .distinct()

        val filteredIntegrationAssignments = IntegrationAssignmentMerger.collapseCurrentBatch(
            integrationAssignments
        )

        val previousMapping = store.getContactMapping(contactLookupKey)
            ?: store.getNumberMapping(normalizedNumber)

        val effectiveSuppressIntegrationAutoMapping = when {
            filteredIntegrationAssignments.isNotEmpty() -> false
            suppressIntegrationAutoMapping != null -> suppressIntegrationAutoMapping
            previousMapping?.suppressIntegrationAutoMapping == true -> true
            else -> false
        }

        val mapping = PhoneNumberMapping(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey,
            projectId = projectId,
            tagIds = filteredTagIds,
            billable = billable,
            integrationAssignments = if (effectiveSuppressIntegrationAutoMapping) {
                emptyList()
            } else {
                filteredIntegrationAssignments
            },
            suppressIntegrationAutoMapping = effectiveSuppressIntegrationAutoMapping
        )

        if (contactLookupKey != null) {
            store.saveContactMapping(mapping)
        }

        if (normalizedNumber != null) {
            store.saveNumberMapping(mapping)
        }

        lastIntegrationAssignmentStore.saveForContext(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey,
            assignments = mapping.integrationAssignments
        )

        Log.d(
            TAG,
            "saveMappingForContext: normalizedNumber=$normalizedNumber, " +
                    "contactLookupKey=$contactLookupKey, " +
                    "projectId=$projectId, tagIds=$filteredTagIds, " +
                    "suppressIntegrationAutoMapping=$effectiveSuppressIntegrationAutoMapping, " +
                    "integrationAssignments=${mapping.integrationAssignments.joinToString { assignment ->
                        "${assignment.linkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                    }}"
        )
    }

    private suspend fun resolveContactLookupKey(number: String?): String? {
        return try {
            number
                ?.takeIf { it.isNotBlank() }
                ?.let { contactsRepository.getByPhoneNumber(it) }
                ?.lookupKey
        } catch (_: Throwable) {
            null
        }
    }

    private companion object {
        private const val TAG = "PhoneNumberMatcher"
    }
}