package cz.jagu.calltracker.core.timesmith.model

data class TimeEntryLinkRequest(
    val linkType: String,
    val externalIssueId: String,
    val externalIssueKey: String? = null,
    val externalIssueTitle: String? = null,
    val externalIssueUrl: String? = null,
    val externalProjectName: String? = null,
    val activityId: Int? = null
)

data class TimesmithTimeEntryLink(
    val id: String,
    val timeEntryId: String,
    val instanceId: String,
    val linkType: String,
    val externalIssueId: String,
    val externalIssueKey: String? = null,
    val externalIssueTitle: String? = null,
    val externalIssueUrl: String? = null
)

data class DeleteTimeEntryLinkResponse(
    val ok: Boolean
)
