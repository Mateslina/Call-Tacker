package cz.cvut.fit.calltracker.core.timesmith.model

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

data class TimesmithTimeEntry(
    val id: String,
    val description: String?,
    val billable: Boolean,
    val startTime: String,
    val endTime: String?,
    val duration: Long?,
    val projectId: String? = null,
    val tagIds: List<String>? = null
) {
    val safeTagIds: List<String>
        get() = tagIds.orEmpty().filter { it.isNotBlank() }
}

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