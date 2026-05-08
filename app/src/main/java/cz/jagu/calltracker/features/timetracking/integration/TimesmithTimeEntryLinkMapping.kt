package cz.jagu.calltracker.features.timetracking.integration

import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

fun TimesmithTimeEntryLink.toIntegrationAssignment(
    fallbackIntegrationId: String? = null
): TimeEntryIntegrationAssignment? {
    if (instanceId.isBlank()) return null
    if (externalIssueId.isBlank()) return null

    val resolvedIntegrationId = integrationId
        ?.takeIf { it.isNotBlank() }
        ?: fallbackIntegrationId?.takeIf { it.isNotBlank() }
        ?: return null

    val normalizedType = linkType.lowercase()
    val activity = activityId?.toString()

    return TimeEntryIntegrationAssignment(
        instanceId = instanceId,
        integrationId = resolvedIntegrationId,

        remoteProjectId = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT) {
            externalIssueId
        } else {
            null
        },
        remoteProjectKey = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT) {
            externalIssueKey
        } else {
            null
        },
        remoteProjectName = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT) {
            externalIssueTitle
        } else {
            externalProjectName
        },
        remoteProjectUrl = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT) {
            externalIssueUrl
        } else {
            null
        },

        remoteActivityId = activity,

        remoteIssueId = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE) {
            externalIssueId
        } else {
            null
        },
        remoteIssueKey = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE) {
            externalIssueKey
        } else {
            null
        },
        remoteIssueTitle = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE) {
            externalIssueTitle
        } else {
            null
        },
        remoteIssueUrl = if (normalizedType == TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE) {
            externalIssueUrl
        } else {
            null
        },

        linkType = normalizedType
    ).takeIf { it.isValid }
}