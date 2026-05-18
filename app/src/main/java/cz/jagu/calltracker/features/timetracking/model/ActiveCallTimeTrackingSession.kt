package cz.jagu.calltracker.features.timetracking.model

data class ActiveCallTimeTrackingSession(
    val timesmithEntryId: String,
    val startedAtMillis: Long,
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean,
    val number: String?,
    val contactLookupKey: String?,
    val shouldRestorePausedTimer: Boolean = false,
    val integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
    val suppressIntegrationAutoMapping: Boolean = false
) {
    val safeTagIds: List<String>
        get() = tagIds.filter { it.isNotBlank() }.distinct()

    val safeIntegrationAssignments: List<TimeEntryIntegrationAssignment>
        get() = integrationAssignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
}
