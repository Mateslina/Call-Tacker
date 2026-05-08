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
    val hasProjectTarget: Boolean
        get() = !remoteProjectId.isNullOrBlank()

    val hasActivityTarget: Boolean
        get() = !remoteActivityId.isNullOrBlank()

    val hasIssueTarget: Boolean
        get() = !remoteIssueId.isNullOrBlank()

    val hasAnyRemoteTarget: Boolean
        get() = hasProjectTarget || hasActivityTarget || hasIssueTarget

    val normalizedLinkType: String
        get() = when {
            !linkType.isNullOrBlank() -> linkType
            hasIssueTarget -> LINK_TYPE_ISSUE
            hasProjectTarget -> LINK_TYPE_PROJECT
            hasActivityTarget -> LINK_TYPE_ACTIVITY
            else -> ""
        }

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

        return TimeEntryLinkRequest(
            linkType = LINK_TYPE_PROJECT,
            externalIssueId = remoteProjectId.orEmpty(),
            externalIssueKey = remoteProjectKey ?: remoteProjectId,
            externalIssueTitle = remoteProjectName,
            externalIssueUrl = remoteProjectUrl,
            externalProjectName = remoteProjectName,
            activityId = remoteActivityId?.toIntOrNull()
        )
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
