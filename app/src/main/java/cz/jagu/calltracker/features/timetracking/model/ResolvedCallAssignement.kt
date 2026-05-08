package cz.jagu.calltracker.features.timetracking.model

data class ResolvedCallAssignment(
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean,
    val integrationAssignments: List<TimeEntryIntegrationAssignment>,
    val suppressIntegrationAutoMapping: Boolean = false
) {
    val safeTagIds: List<String>
        get() = tagIds.filter { it.isNotBlank() }.distinct()

    val safeIntegrationAssignments: List<TimeEntryIntegrationAssignment>
        get() = integrationAssignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
}