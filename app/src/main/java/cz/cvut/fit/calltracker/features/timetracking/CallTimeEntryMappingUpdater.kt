package cz.cvut.fit.calltracker.features.timetracking

import cz.cvut.fit.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeEntryMappingUpdater @Inject constructor(
    private val store: CallTimeTrackingStore,
    private val matcher: PhoneNumberProjectMatcher
) {

    fun updateDefaultsFromEditedCallEntry(
        entryId: String,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean
    ) {
        val cleanedTagIds = tagIds.filter { it.isNotBlank() }.distinct()

        val completedContext = store.getCallEntryContext(entryId)
        val activeSession = store.getActiveCallSession()
            ?.takeIf { it.timesmithEntryId == entryId }

        val number = completedContext?.number ?: activeSession?.number
        val contactLookupKey = completedContext?.contactLookupKey ?: activeSession?.contactLookupKey

        if (number != null || contactLookupKey != null) {
            matcher.saveMappingForContext(
                normalizedNumber = PhoneNumberNormalizer.normalize(number),
                contactLookupKey = contactLookupKey,
                projectId = projectId,
                tagIds = cleanedTagIds,
                billable = billable
            )

            store.saveLastCallContext(
                CallTimeTrackingStore.LastCallContext(
                    number = number,
                    contactLookupKey = contactLookupKey
                )
            )
        }

        if (activeSession != null) {
            store.updateActiveCallSessionAssignment(
                projectId = projectId,
                tagIds = cleanedTagIds,
                billable = billable
            )
        }
    }
}