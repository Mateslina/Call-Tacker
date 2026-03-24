package cz.cvut.fit.calltracker.features.timetracking.matcher

data class PhoneNumberMapping(
    val normalizedNumber: String,
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean
)