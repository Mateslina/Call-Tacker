package cz.jagu.calltracker.features.timetracking

import cz.jagu.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeEntryMappingUpdater @Inject constructor(
    private val store: CallTimeTrackingStore,
    private val matcher: PhoneNumberProjectMatcher,
    private val assignmentResolver: TimeEntryAssignmentResolver
) {

    suspend fun updateDefaultsFromEditedCallEntry(
        entryId: String,
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        explicitIntegrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList()
    ) {
        val cleanedTagIds = tagIds
            .filter { it.isNotBlank() }
            .distinct()

        val completedContext = store.getCallEntryContext(entryId)
        val activeSession = store.getActiveCallSession()
            ?.takeIf { it.timesmithEntryId == entryId }

        val number = completedContext?.number ?: activeSession?.number
        val contactLookupKey = completedContext?.contactLookupKey ?: activeSession?.contactLookupKey

        val existingIntegrationAssignments = when {
            explicitIntegrationAssignments.isNotEmpty() -> explicitIntegrationAssignments
            activeSession != null -> activeSession.safeIntegrationAssignments
            else -> emptyList()
        }

        val resolvedAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = projectId,
            tagIds = cleanedTagIds,
            billable = billable,
            explicitIntegrationAssignments = existingIntegrationAssignments
        )

        if (number != null || contactLookupKey != null) {
            val normalizedNumber = PhoneNumberNormalizer.normalize(number)

            matcher.saveMappingForContext(
                normalizedNumber = normalizedNumber,
                contactLookupKey = contactLookupKey,
                projectId = resolvedAssignment.projectId,
                tagIds = resolvedAssignment.safeTagIds,
                billable = resolvedAssignment.billable,
                integrationAssignments = resolvedAssignment.safeIntegrationAssignments
            )

            if (existingIntegrationAssignments.isNotEmpty()) {
                matcher.rememberLastIntegrationAssignmentsForContext(
                    normalizedNumber = normalizedNumber,
                    contactLookupKey = contactLookupKey,
                    assignments = existingIntegrationAssignments
                )
            }

            store.saveLastCallContext(
                CallTimeTrackingStore.LastCallContext(
                    number = number,
                    contactLookupKey = contactLookupKey
                )
            )
        }

        if (activeSession != null) {
            store.updateActiveCallSessionAssignment(
                projectId = resolvedAssignment.projectId,
                tagIds = resolvedAssignment.safeTagIds,
                billable = resolvedAssignment.billable,
                integrationAssignments = resolvedAssignment.safeIntegrationAssignments
            )
        }
    }
}