package cz.jagu.calltracker.features.timetracking.integration

import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

object IntegrationAssignmentMerger {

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
        val projectFallback = fallbacks.firstOrNull {
            !it.remoteProjectId.isNullOrBlank()
        }
        val activityFallback = fallbacks.firstOrNull {
            !it.remoteActivityId.isNullOrBlank()
        }
        val issueFallback = fallbacks.firstOrNull {
            !it.remoteIssueId.isNullOrBlank()
        }

        val resolvedLinkType = when {
            primary.normalizedLinkType == TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE ||
                    !primary.remoteIssueId.isNullOrBlank() -> {
                TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE
            }

            primary.normalizedLinkType == TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT ||
                    !primary.remoteProjectId.isNullOrBlank() -> {
                TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
            }

            primary.normalizedLinkType == TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY ||
                    !primary.remoteActivityId.isNullOrBlank() -> {
                TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY
            }

            else -> primary.linkType
        }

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
            linkType = resolvedLinkType
        )
    }
}