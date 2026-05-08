package cz.jagu.calltracker.features.timetracking.model

import cz.jagu.calltracker.core.timesmith.model.TimeEntryLinkRequest

data class TimeEntryIntegrationAssignment(
    val instanceId: String,
    val integrationId: String,
    val remoteProjectId: String? = null,
    val remoteProjectKey: String? = null,
    val remoteProjectName: String? = null,
    val remoteProjectUrl: String? = null,
    val remoteActivityId: String? = null,
    val remoteActivityName: String? = null,
    val remoteIssueId: String? = null,
    val remoteIssueKey: String? = null,
    val remoteIssueTitle: String? = null,
    val remoteIssueUrl: String? = null,
    val linkType: String? = null
) {
    val normalizedLinkType: String
        get() = when {
            linkType.equals(LINK_TYPE_ISSUE, ignoreCase = true) -> LINK_TYPE_ISSUE
            linkType.equals(LINK_TYPE_PROJECT, ignoreCase = true) -> LINK_TYPE_PROJECT
            linkType.equals(LINK_TYPE_ACTIVITY, ignoreCase = true) -> LINK_TYPE_ACTIVITY
            !remoteIssueId.isNullOrBlank() -> LINK_TYPE_ISSUE
            !remoteProjectId.isNullOrBlank() -> LINK_TYPE_PROJECT
            !remoteActivityId.isNullOrBlank() -> LINK_TYPE_ACTIVITY
            else -> ""
        }

    val hasIssueTarget: Boolean
        get() = normalizedLinkType == LINK_TYPE_ISSUE &&
                !remoteIssueId.isNullOrBlank()

    val hasProjectTarget: Boolean
        get() = normalizedLinkType == LINK_TYPE_PROJECT &&
                !remoteProjectId.isNullOrBlank()

    val hasActivityTarget: Boolean
        get() = !remoteActivityId.isNullOrBlank()

    val hasAnyRemoteTarget: Boolean
        get() = hasIssueTarget ||
                hasProjectTarget ||
                hasActivityTarget ||
                !remoteIssueId.isNullOrBlank() ||
                !remoteProjectId.isNullOrBlank()

    val isValid: Boolean
        get() = instanceId.isNotBlank() &&
                integrationId.isNotBlank() &&
                hasAnyRemoteTarget

    val canCreateTimeEntryLink: Boolean
        get() = instanceId.isNotBlank() &&
                integrationId.isNotBlank() &&
                (hasIssueTarget || hasProjectTarget)

    fun toLinkRequestOrNull(): TimeEntryLinkRequest? {
        if (!canCreateTimeEntryLink) return null

        if (hasIssueTarget) {
            return TimeEntryLinkRequest(
                linkType = LINK_TYPE_ISSUE,
                externalIssueId = remoteIssueId.orEmpty(),
                externalIssueKey = remoteIssueKey,
                externalIssueTitle = remoteIssueTitle,
                externalIssueUrl = remoteIssueUrl,
                externalProjectName = remoteProjectName,
                activityId = remoteActivityId?.toIntOrNull()
            )
        }

        if (hasProjectTarget) {
            return TimeEntryLinkRequest(
                linkType = LINK_TYPE_PROJECT,
                externalIssueId = remoteProjectId.orEmpty(),
                externalIssueKey = remoteProjectKey,
                externalIssueTitle = remoteProjectName,
                externalIssueUrl = remoteProjectUrl,
                externalProjectName = remoteProjectName,
                activityId = remoteActivityId?.toIntOrNull()
            )
        }

        return null
    }

    fun dedupeKey(): String {
        return buildString {
            append(instanceId)
            append("|")
            append(integrationId)
            append("|")
            append(remoteProjectId.orEmpty())
            append("|")
            append(remoteProjectKey.orEmpty())
            append("|")
            append(remoteActivityId.orEmpty())
            append("|")
            append(remoteIssueId.orEmpty())
            append("|")
            append(remoteIssueKey.orEmpty())
            append("|")
            append(normalizedLinkType)
        }
    }

    companion object {
        const val LINK_TYPE_PROJECT = "project"
        const val LINK_TYPE_ACTIVITY = "activity"
        const val LINK_TYPE_ISSUE = "issue"
    }
}