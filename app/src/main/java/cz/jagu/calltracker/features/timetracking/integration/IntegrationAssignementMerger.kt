package cz.jagu.calltracker.features.timetracking.integration

import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

object IntegrationAssignmentMerger {

    /**
     * Normalizes one current batch of assignments.
     *
     * Inside one batch, issue is more specific than project for the same
     * integration instance. This is still correct because Timesmith stores only
     * one link per timeEntryId + instanceId.
     *
     * This function does NOT compare old vs new state.
     */
    fun collapseCurrentBatch(
        assignments: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        return assignments
            .filter { it.isValid }
            .groupBy { it.instanceId to it.integrationId }
            .values
            .mapNotNull { group ->
                val issue = group.firstOrNull { it.hasIssueTarget }
                val project = group.firstOrNull { it.hasProjectTarget }
                val activity = group.firstOrNull { it.hasActivityTarget }

                when {
                    issue != null -> mergeMetadata(
                        primary = issue.copy(
                            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE
                        ),
                        fallbacks = group.filter { it !== issue }
                    )

                    project != null -> mergeMetadata(
                        primary = project.copy(
                            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
                        ),
                        fallbacks = group.filter { it !== project }
                    )

                    activity != null -> activity.copy(
                        linkType = activity.linkType
                            ?: TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY
                    )

                    else -> null
                }
            }
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
    }

    /**
     * Merges old and new assignment state.
     *
     * Important:
     * INCOMING state wins over EXISTING state.
     *
     * This is needed because the user's last Timesmith edit must be respected.
     * If an old saved mapping points to a concrete Redmine issue and the latest
     * Timesmith entry was changed back to a generic Redmine project link, the
     * project link must replace the issue link.
     */
    fun mergeIncomingWins(
        existing: List<TimeEntryIntegrationAssignment>,
        incoming: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        val normalizedExisting = collapseCurrentBatch(existing)
        val normalizedIncoming = collapseCurrentBatch(incoming)

        val keys = (normalizedExisting + normalizedIncoming)
            .map { it.instanceId to it.integrationId }
            .distinct()

        return keys
            .mapNotNull { key ->
                val incomingForKey = normalizedIncoming.firstOrNull {
                    it.instanceId == key.first && it.integrationId == key.second
                }

                val existingForKey = normalizedExisting.firstOrNull {
                    it.instanceId == key.first && it.integrationId == key.second
                }

                when {
                    incomingForKey != null && existingForKey != null -> mergeMetadata(
                        primary = incomingForKey,
                        fallbacks = listOf(existingForKey)
                    )

                    incomingForKey != null -> incomingForKey
                    else -> existingForKey
                }
            }
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
    }

    fun mergeMetadata(
        primary: TimeEntryIntegrationAssignment,
        fallbacks: List<TimeEntryIntegrationAssignment>
    ): TimeEntryIntegrationAssignment {
        val projectFallback = fallbacks.firstOrNull { it.hasProjectTarget }
        val activityFallback = fallbacks.firstOrNull { it.hasActivityTarget }
        val issueFallback = fallbacks.firstOrNull { it.hasIssueTarget }

        return primary.copy(
            remoteProjectId = primary.remoteProjectId
                ?: projectFallback?.remoteProjectId
                ?: issueFallback?.remoteProjectId,
            remoteProjectKey = primary.remoteProjectKey
                ?: projectFallback?.remoteProjectKey
                ?: issueFallback?.remoteProjectKey,
            remoteProjectName = primary.remoteProjectName
                ?: projectFallback?.remoteProjectName
                ?: issueFallback?.remoteProjectName,
            remoteProjectUrl = primary.remoteProjectUrl
                ?: projectFallback?.remoteProjectUrl
                ?: issueFallback?.remoteProjectUrl,
            remoteActivityId = primary.remoteActivityId
                ?: activityFallback?.remoteActivityId
                ?: projectFallback?.remoteActivityId
                ?: issueFallback?.remoteActivityId,
            remoteActivityName = primary.remoteActivityName
                ?: activityFallback?.remoteActivityName
                ?: projectFallback?.remoteActivityName
                ?: issueFallback?.remoteActivityName,
            linkType = when {
                primary.hasIssueTarget -> TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE
                primary.hasProjectTarget -> TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
                primary.hasActivityTarget -> primary.linkType
                    ?: TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY

                else -> primary.linkType
            }
        )
    }
}