package cz.cvut.fit.calltracker.features.timetracking.matcher

import android.util.Log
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
        } catch (t: Throwable) {
            Log.w(TAG, "resolveForNumber: failed to resolve lookupKey for number=$number", t)
            null
        }

        val result = resolveForContext(
            normalizedNumber = normalized,
            contactLookupKey = contactLookupKey
        )

        Log.d(
            TAG,
            "resolveForNumber: number=$number, normalized=$normalized, lookupKey=$contactLookupKey, resultProjectId=${result?.projectId}, resultTagIds=${result?.tagIds}, resultBillable=${result?.billable}"
        )

        return result
    }

    fun resolveForContext(
        normalizedNumber: String?,
        contactLookupKey: String?
    ): PhoneNumberMapping? {
        val contactMapping = store.getContactMapping(contactLookupKey)
        val numberMapping = store.getNumberMapping(normalizedNumber)
        val result = contactMapping ?: numberMapping

        Log.d(
            TAG,
            "resolveForContext: normalizedNumber=$normalizedNumber, contactLookupKey=$contactLookupKey, contactMappingProject=${contactMapping?.projectId}, contactMappingTagIds=${contactMapping?.tagIds}, numberMappingProject=${numberMapping?.projectId}, numberMappingTagIds=${numberMapping?.tagIds}, finalProject=${result?.projectId}, finalTagIds=${result?.tagIds}, finalBillable=${result?.billable}"
        )

        return result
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
        } catch (t: Throwable) {
            Log.w(TAG, "saveMapping: failed to resolve lookupKey for number=$number", t)
            null
        }

        Log.d(
            TAG,
            "saveMapping: number=$number, normalized=$normalized, lookupKey=$contactLookupKey, projectId=$projectId, tagIds=$tagIds, billable=$billable"
        )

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
            Log.d(
                TAG,
                "saveMappingForContext skipped: normalizedNumber and contactLookupKey are both null, projectId=$projectId, tagIds=$tagIds, billable=$billable"
            )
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

        Log.d(
            TAG,
            "saveMappingForContext: normalizedNumber=$normalizedNumber, contactLookupKey=$contactLookupKey, projectId=$projectId, rawTagIds=$tagIds, filteredTagIds=$filteredTagIds, billable=$billable"
        )

        if (contactLookupKey != null) {
            store.saveContactMapping(mapping)
            Log.d(TAG, "saveMappingForContext: saved contact mapping for lookupKey=$contactLookupKey")
        }

        if (normalizedNumber != null) {
            store.saveNumberMapping(mapping)
            Log.d(TAG, "saveMappingForContext: saved number mapping for normalizedNumber=$normalizedNumber")
        }
    }

    private companion object {
        private const val TAG = "PhoneNumberMatcher"
    }
}