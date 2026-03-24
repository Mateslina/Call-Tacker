package cz.cvut.fit.calltracker.features.timetracking.model

data class CallAssignmentProfile(
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean
) {
    val safeTagIds: List<String>
        get() = tagIds.filter { it.isNotBlank() }
}