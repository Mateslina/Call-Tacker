package cz.jagu.calltracker.features.timetracking.matcher

import cz.jagu.calltracker.features.contacts.domain.ContactsRepository
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberProjectMatcher @Inject constructor(
    private val store: PhoneNumberMappingStore,
    private val contactsRepository: ContactsRepository
) {

    suspend fun resolveForNumber(number: String?): PhoneNumberMapping? {
        val normalized = PhoneNumberNormalizer.normalize(number)

        val contactLookupKey = try {
            number
                ?.takeIf { it.isNotBlank() }
                ?.let { contactsRepository.getByPhoneNumber(it) }
                ?.lookupKey
        } catch (_: Throwable) {
            null
        }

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
        return contactMapping ?: numberMapping
    }

    suspend fun saveMapping(
        number: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList()
    ) {
        val normalized = PhoneNumberNormalizer.normalize(number)

        val contactLookupKey = try {
            number
                ?.takeIf { it.isNotBlank() }
                ?.let { contactsRepository.getByPhoneNumber(it) }
                ?.lookupKey
        } catch (_: Throwable) {
            null
        }

        saveMappingForContext(
            normalizedNumber = normalized,
            contactLookupKey = contactLookupKey,
            projectId = projectId,
            tagIds = tagIds,
            billable = billable,
            integrationAssignments = integrationAssignments
        )
    }

    fun saveMappingForContext(
        normalizedNumber: String?,
        contactLookupKey: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList()
    ) {
        if (normalizedNumber == null && contactLookupKey == null) {
            return
        }

        val filteredTagIds = tagIds
            .filter { it.isNotBlank() }
            .distinct()

        val filteredIntegrationAssignments = integrationAssignments
            .filter { it.isValid }
            .distinctBy { assignment ->
                buildString {
                    append(assignment.instanceId)
                    append("|")
                    append(assignment.integrationId)
                    append("|")
                    append(assignment.remoteProjectId.orEmpty())
                    append("|")
                    append(assignment.remoteActivityId.orEmpty())
                    append("|")
                    append(assignment.remoteIssueId.orEmpty())
                    append("|")
                    append(assignment.remoteIssueKey.orEmpty())
                }
            }

        val mapping = PhoneNumberMapping(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey,
            projectId = projectId,
            tagIds = filteredTagIds,
            billable = billable,
            integrationAssignments = filteredIntegrationAssignments
        )

        if (contactLookupKey != null) {
            store.saveContactMapping(mapping)
        }

        if (normalizedNumber != null) {
            store.saveNumberMapping(mapping)
        }
    }
}