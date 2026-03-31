package cz.cvut.fit.calltracker.features.timetracking.matcher

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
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
        billable: Boolean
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
            billable = billable
        )
    }

    fun saveMappingForContext(
        normalizedNumber: String?,
        contactLookupKey: String?,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean
    ) {
        if (normalizedNumber == null && contactLookupKey == null) {
            return
        }

        val filteredTagIds = tagIds.filter { it.isNotBlank() }

        val mapping = PhoneNumberMapping(
            normalizedNumber = normalizedNumber,
            contactLookupKey = contactLookupKey,
            projectId = projectId,
            tagIds = filteredTagIds,
            billable = billable
        )

        if (contactLookupKey != null) {
            store.saveContactMapping(mapping)
        }

        if (normalizedNumber != null) {
            store.saveNumberMapping(mapping)
        }
    }
}
