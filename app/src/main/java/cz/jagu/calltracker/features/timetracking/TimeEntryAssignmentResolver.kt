package cz.jagu.calltracker.features.timetracking

import cz.jagu.calltracker.features.settings.domain.TimeTrackingSettings
import cz.jagu.calltracker.features.timetracking.integration.TimesmithIntegrationAssignmentResolver
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberMapping
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.ResolvedCallAssignment
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeEntryAssignmentResolver @Inject constructor(
    private val matcher: PhoneNumberProjectMatcher,
    private val settings: TimeTrackingSettings,
    private val integrationAssignmentResolver: TimesmithIntegrationAssignmentResolver
) {

    suspend fun resolveForNumber(
        number: String?,
        requiredSyncTagId: String? = null
    ): ResolvedCallAssignment {
        val mapping = matcher.resolveForNumber(number)

        return resolveFromMappingOrDefaults(
            mapping = mapping,
            requiredSyncTagId = requiredSyncTagId
        )
    }

    suspend fun resolveFromMappingOrDefaults(
        mapping: PhoneNumberMapping?,
        requiredSyncTagId: String? = null
    ): ResolvedCallAssignment {
        val projectId = mapping?.projectId ?: settings.getDefaultProject()
        val tagIds = ensureRequiredSyncTagId(
            tagIds = mapping?.tagIds ?: settings.getDefaultTags(),
            requiredSyncTagId = requiredSyncTagId
        )
        val billable = mapping?.billable ?: settings.isDefaultBillable()
        val suppressIntegrationAutoMapping = mapping?.suppressIntegrationAutoMapping == true

        val integrationAssignments = if (suppressIntegrationAutoMapping) {
            emptyList()
        } else {
            integrationAssignmentResolver.resolveForAssignment(
                projectId = projectId,
                tagIds = tagIds,
                explicitAssignments = mapping?.integrationAssignments.orEmpty()
            )
        }

        return ResolvedCallAssignment(
            projectId = projectId,
            tagIds = tagIds,
            billable = billable,
            integrationAssignments = integrationAssignments,
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )
    }

    suspend fun resolveForSelectedAssignment(
        projectId: String?,
        tagIds: List<String>,
        billable: Boolean,
        explicitIntegrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
        requiredSyncTagId: String? = null,
        suppressIntegrationAutoMapping: Boolean = false
    ): ResolvedCallAssignment {
        val cleanedTagIds = ensureRequiredSyncTagId(
            tagIds = tagIds,
            requiredSyncTagId = requiredSyncTagId
        )

        val integrationAssignments = if (suppressIntegrationAutoMapping) {
            emptyList()
        } else {
            integrationAssignmentResolver.resolveForAssignment(
                projectId = projectId,
                tagIds = cleanedTagIds,
                explicitAssignments = explicitIntegrationAssignments
            )
        }

        return ResolvedCallAssignment(
            projectId = projectId,
            tagIds = cleanedTagIds,
            billable = billable,
            integrationAssignments = integrationAssignments,
            suppressIntegrationAutoMapping = suppressIntegrationAutoMapping
        )
    }

    private fun ensureRequiredSyncTagId(
        tagIds: List<String>,
        requiredSyncTagId: String?
    ): List<String> {
        val cleaned = tagIds
            .filter { it.isNotBlank() }
            .distinct()
            .toMutableList()

        if (!requiredSyncTagId.isNullOrBlank() && requiredSyncTagId !in cleaned) {
            cleaned.add(requiredSyncTagId)
        }

        return cleaned
    }
}