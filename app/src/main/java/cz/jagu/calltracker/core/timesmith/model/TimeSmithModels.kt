package cz.jagu.calltracker.core.timesmith.model

import com.google.gson.annotations.SerializedName
import kotlin.collections.orEmpty

data class TimesmithLoginRequest(
    val email: String,
    val password: String
)

data class TimesmithRegisterRequest(
    val email: String,
    val name: String,
    val password: String
)

data class TimesmithUser(
    val id: String,
    val email: String,
    val name: String?,
    val avatarUrl: String?,
    val isAdmin: Boolean,
    val passwordVersion: Int?
)

data class TimesmithConsent(
    val analytics: Boolean,
    val ads: Boolean
)

data class TimesmithLoginResponse(
    val user: TimesmithUser,
    val token: String,
    val consent: TimesmithConsent?
)

data class TimesmithMeResponse(
    val user: TimesmithUser,
    val consent: TimesmithConsent?
)

data class TimesmithTokenResponse(
    val token: String
)

data class TimesmithProject(
    val id: String,
    val name: String,
    val color: String?,
    val description: String?,
    val currency: String?
)

data class TimesmithTag(
    val id: String,
    val name: String,
    val color: String?
)

data class CreateTimesmithTagRequest(
    val name: String,
    val color: String?
)

data class TimesmithTimeEntryTag(
    @SerializedName("timeEntryId")
    val timeEntryId: String? = null,

    @SerializedName("tagId")
    val tagId: String,

    @SerializedName("tag")
    val tag: TimesmithTag? = null
)

data class TimesmithTimeEntry(
    val id: String,
    val description: String?,
    val billable: Boolean,
    val startTime: String,
    val endTime: String?,
    val duration: Long?,
    val projectId: String? = null,
    val tagIds: List<String>? = null,

    @SerializedName("timeEntryTags")
    val timeEntryTags: List<TimesmithTimeEntryTag>? = null,

    @SerializedName("links")
    val linksPayload: List<TimesmithTimeEntryLink>? = null,

    @SerializedName("timeEntryLinks")
    val timeEntryLinksPayload: List<TimesmithTimeEntryLink>? = null,

    @SerializedName("integrationLinks")
    val integrationLinksPayload: List<TimesmithTimeEntryLink>? = null,

    val cachedLinks: List<TimesmithTimeEntryLink>? = null
) {
    val safeTagIds: List<String>
        get() {
            val directTagIds = tagIds
                .orEmpty()
                .filter { it.isNotBlank() }

            if (directTagIds.isNotEmpty()) {
                return directTagIds.distinct()
            }

            return timeEntryTags
                .orEmpty()
                .map { it.tagId }
                .filter { it.isNotBlank() }
                .distinct()
        }

    val links: List<TimesmithTimeEntryLink>
        get() {
            val all =
                linksPayload.orEmpty() +
                        timeEntryLinksPayload.orEmpty() +
                        integrationLinksPayload.orEmpty() +
                        cachedLinks.orEmpty()

            return all
                .filter {
                    it.instanceId.isNotBlank() &&
                            it.externalIssueId.isNotBlank() &&
                            it.linkType.isNotBlank()
                }
                .distinctBy {
                    "${it.timeEntryId}|${it.instanceId}|${it.linkType}|${it.externalIssueId}|${it.externalIssueKey.orEmpty()}"
                }
        }

    val hasExplicitLinksPayload: Boolean
        get() = linksPayload != null ||
                timeEntryLinksPayload != null ||
                integrationLinksPayload != null
}
data class TimesmithTimeEntriesResponse(
    val entries: List<TimesmithTimeEntry>,
    val total: Int
)

data class StartTimesmithTimerRequest(
    val description: String,
    val billable: Boolean,
    val projectId: String? = null,
    val tagIds: List<String> = emptyList()
)

data class UpdateTimesmithTimeEntryRequest(
    val description: String,
    val billable: Boolean,
    val startTime: String,
    val endTime: String,
    val projectId: String? = null,
    val tagIds: List<String> = emptyList()
)

data class TimesmithIntegrationAdapter(
    val id: String,
    val name: String,
    val capabilities: Map<String, Any?>? = null,
    val settingsFields: List<Map<String, Any?>>? = null,
    val instances: List<TimesmithIntegrationInstance> = emptyList()
)

data class TimesmithIntegrationInstance(
    val instanceId: String,
    val name: String,
    val enabled: Boolean,
    val settings: Map<String, Any?>? = null,

    /**
     * Remote project id -> local Timesmith project id.
     */
    val projectMappings: Map<String, String> = emptyMap(),

    /**
     * Remote activity id -> local Timesmith tag id.
     */
    val tagMappings: Map<String, String> = emptyMap()
)

data class TimesmithRemoteProject(
    val id: String? = null,
    val name: String? = null,
    val key: String? = null,
    val url: String? = null
)

data class TimesmithRemoteActivity(
    val id: String? = null,
    val name: String? = null
)

data class TimesmithRemoteIssue(
    val id: String? = null,
    val key: String? = null,
    val title: String? = null,
    val subject: String? = null,
    val url: String? = null,
    val projectId: String? = null
)

data class TimesmithWorkspace(
    val id: String,
    val name: String
)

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
    val integrationId: String? = null,
    val linkType: String,
    val externalIssueId: String,
    val externalIssueKey: String? = null,
    val externalIssueTitle: String? = null,
    val externalIssueUrl: String? = null,
    val externalProjectName: String? = null,
    val activityId: Int? = null,
    val pushedAt: String? = null,
    val pushExternalId: String? = null,
    val createdAt: String? = null
)

data class DeleteTimeEntryLinkResponse(
    val ok: Boolean
)