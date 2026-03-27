package cz.cvut.fit.calltracker.core.timesmith.local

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
    val createdAtEpochMillis: Long,
    val dedupeKey: String
)