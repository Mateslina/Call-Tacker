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

        val latestIntegrationState = resolveLatestIntegrationState(
            entryId = entryId,
            explicitIntegrationAssignments = explicitIntegrationAssignments
        )

        val resolvedAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = projectId,
            tagIds = cleanedTagIds,
            billable = billable,
            explicitIntegrationAssignments = latestIntegrationState.assignments,
            suppressIntegrationAutoMapping = latestIntegrationState.suppressIntegrationAutoMapping
        )

        if (number != null || contactLookupKey != null) {
            val normalizedNumber = PhoneNumberNormalizer.normalize(number)

            matcher.saveMappingForContext(
                normalizedNumber = normalizedNumber,
                contactLookupKey = contactLookupKey,
                projectId = resolvedAssignment.projectId,
                tagIds = resolvedAssignment.safeTagIds,
                billable = resolvedAssignment.billable,
                integrationAssignments = resolvedAssignment.safeIntegrationAssignments,
                suppressIntegrationAutoMapping = resolvedAssignment.suppressIntegrationAutoMapping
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
                integrationAssignments = resolvedAssignment.safeIntegrationAssignments,
                suppressIntegrationAutoMapping = resolvedAssignment.suppressIntegrationAutoMapping
            )
        }
    }

    private suspend fun resolveLatestIntegrationState(
        entryId: String,
        explicitIntegrationAssignments: List<TimeEntryIntegrationAssignment>
    ): LatestIntegrationState {
        val cleanedExplicit = IntegrationAssignmentMerger.collapseCurrentBatch(
            explicitIntegrationAssignments
        )

        if (cleanedExplicit.isNotEmpty()) {
            return LatestIntegrationState(
                assignments = cleanedExplicit,
                suppressIntegrationAutoMapping = false
            )
        }

        if (entryId.isBlank() || !timesmithRepository.isLoggedIn()) {
            return LatestIntegrationState(
                assignments = emptyList(),
                suppressIntegrationAutoMapping = false
            )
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
        }.getOrNull() ?: return LatestIntegrationState(
            assignments = emptyList(),
            suppressIntegrationAutoMapping = false
        )

        val assignments = detailedEntry.toIntegrationAssignments(
            integrations = integrations
        )

        return LatestIntegrationState(
            assignments = assignments,
            suppressIntegrationAutoMapping = assignments.isEmpty()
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

    private data class LatestIntegrationState(
        val assignments: List<TimeEntryIntegrationAssignment>,
        val suppressIntegrationAutoMapping: Boolean
    )

    private companion object {
        private const val TAG = "CallMappingUpdater"
    }
}