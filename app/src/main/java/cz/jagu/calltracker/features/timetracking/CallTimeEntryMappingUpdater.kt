package cz.jagu.calltracker.features.timetracking

import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.features.timetracking.data.CallTimeTrackingStore
import cz.jagu.calltracker.features.timetracking.integration.IntegrationAssignmentMerger
import cz.jagu.calltracker.features.timetracking.integration.toIntegrationAssignment
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallTimeEntryMappingUpdater @Inject constructor(
    private val store: CallTimeTrackingStore,
    private val matcher: PhoneNumberProjectMatcher,
    private val assignmentResolver: TimeEntryAssignmentResolver,
    private val timesmithRepository: TimesmithRepository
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

        /*
         * Important:
         * Do not blindly reuse activeSession.safeIntegrationAssignments here.
         *
         * The active session may still contain an older Redmine issue link. If the
         * user later changes the Timesmith entry back to a generic project link,
         * reusing the old session assignment would save the issue again and the
         * next automatic call would incorrectly link to that old issue.
         *
         * Therefore the order is:
         * 1. use explicitly supplied fresh assignments, if caller provided them
         * 2. otherwise read the current entry detail from Timesmith and use its links
         * 3. otherwise fall back to normal project/tag integration mappings
         */
        val latestExplicitAssignments = resolveLatestExplicitIntegrationAssignments(
            entryId = entryId,
            explicitIntegrationAssignments = explicitIntegrationAssignments
        )

        val resolvedAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = projectId,
            tagIds = cleanedTagIds,
            billable = billable,
            explicitIntegrationAssignments = latestExplicitAssignments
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

    private suspend fun resolveLatestExplicitIntegrationAssignments(
        entryId: String,
        explicitIntegrationAssignments: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        val cleanedExplicit = IntegrationAssignmentMerger.collapseCurrentBatch(
            explicitIntegrationAssignments
        )

        if (cleanedExplicit.isNotEmpty()) {
            return cleanedExplicit
        }

        if (entryId.isBlank() || !timesmithRepository.isLoggedIn()) {
            return emptyList()
        }

        val integrations = runCatching {
            timesmithRepository.refreshIntegrations(force = true)
            timesmithRepository.getCachedIntegrations()
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not refresh integrations while updating edited call mapping",
                throwable
            )
        }.getOrDefault(emptyList())

        val detailedEntry = runCatching {
            timesmithRepository.getTimeEntry(entryId)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not load detailed time entry while updating edited call mapping: entryId=$entryId",
                throwable
            )
        }.getOrNull() ?: return emptyList()

        return detailedEntry.toIntegrationAssignments(
            integrations = integrations
        )
    }

    private fun TimesmithTimeEntry.toIntegrationAssignments(
        integrations: List<TimesmithIntegrationAdapter>
    ): List<TimeEntryIntegrationAssignment> {
        return IntegrationAssignmentMerger.collapseCurrentBatch(
            links.mapNotNull { link ->
                link.toIntegrationAssignment(
                    fallbackIntegrationId = findIntegrationIdForInstance(
                        instanceId = link.instanceId,
                        integrations = integrations
                    )
                )
            }
        )
    }

    private fun findIntegrationIdForInstance(
        instanceId: String,
        integrations: List<TimesmithIntegrationAdapter>
    ): String? {
        if (instanceId.isBlank()) return null

        return integrations.firstOrNull { adapter ->
            adapter.instances.any { instance ->
                instance.instanceId == instanceId
            }
        }?.id
    }

    private companion object {
        private const val TAG = "CallMappingUpdater"
    }
}