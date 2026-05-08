package cz.jagu.calltracker.core.timesmith.model

import com.google.gson.annotations.SerializedName

data class TimesmithConsent(
    val analytics: Boolean,
    val ads: Boolean
)

data class TimesmithUser(
    val id: String,
    val email: String,
    val name: String,
    val avatarUrl: String?,
    val isAdmin: Boolean,
    val passwordVersion: Int
)

data class TimesmithLoginRequest(
    val email: String,
    val password: String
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
    val links: List<TimesmithTimeEntryLink> = emptyList()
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