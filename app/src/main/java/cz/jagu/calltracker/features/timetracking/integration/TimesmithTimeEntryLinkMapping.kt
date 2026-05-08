package cz.jagu.calltracker.features.timetracking.integration

import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

fun TimesmithTimeEntryLink.toIntegrationAssignment(
    integrationId: String
): TimeEntryIntegrationAssignment? {
    if (instanceId.isBlank()) return null
    if (integrationId.isBlank()) return null
    if (externalIssueId.isBlank()) return null

    return TimeEntryIntegrationAssignment(
        instanceId = instanceId,
        integrationId = integrationId,
        remoteProjectId = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT,
                ignoreCase = true
            )
        ) {
            externalIssueId
        } else {
            null
        },
        remoteProjectKey = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT,
                ignoreCase = true
            )
        ) {
            externalIssueKey
        } else {
            null
        },
        remoteProjectName = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT,
                ignoreCase = true
            )
        ) {
            externalIssueTitle
        } else {
            null
        },
        remoteProjectUrl = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT,
                ignoreCase = true
            )
        ) {
            externalIssueUrl
        } else {
            null
        },
        remoteActivityId = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY,
                ignoreCase = true
            )
        ) {
            externalIssueId
        } else {
            null
        },
        remoteIssueId = if (linkType.equals(
                TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE,
                ignoreCase = true
            )
        ) {
            externalIssueId
        } else {
            null
        },
        remoteIssueKey = externalIssueKey,
        remoteIssueTitle = externalIssueTitle,
        remoteIssueUrl = externalIssueUrl,
        linkType = linkType
    ).takeIf { it.isValid }
}
