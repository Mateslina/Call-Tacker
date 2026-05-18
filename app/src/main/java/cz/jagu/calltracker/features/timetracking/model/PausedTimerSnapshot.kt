package cz.jagu.calltracker.features.timetracking.model

data class PausedTimerSnapshot(
    val description: String,
    val billable: Boolean,
    val projectId: String?,
    val tagIds: List<String>,
    val integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
    val number: String? = null,
    val contactLookupKey: String? = null,
    val startedAtMillis: Long? = null,
    val timesmithEntryId: String? = null,
    val pausedAtMillis: Long? = null,
    val isCallSession: Boolean = false,
    val suppressIntegrationAutoMapping: Boolean = false
) {
    val safeTagIds: List<String>
        get() = tagIds.filter { it.isNotBlank() }.distinct()

    val safeIntegrationAssignments: List<TimeEntryIntegrationAssignment>
        get() = integrationAssignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
}
