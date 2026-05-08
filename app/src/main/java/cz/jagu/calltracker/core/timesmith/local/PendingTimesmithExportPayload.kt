package cz.jagu.calltracker.core.timesmith.local

import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment

data class PendingTimesmithExportPayload(
    val callLogId: String,
    val number: String,
    val displayName: String?,
    val description: String,
    val startTime: String,
    val endTime: String,
    val durationSeconds: Long,
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean,
    val integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList(),
    val createdTimeEntryId: String? = null,
    val createdAtEpochMillis: Long,
    val dedupeKey: String
)