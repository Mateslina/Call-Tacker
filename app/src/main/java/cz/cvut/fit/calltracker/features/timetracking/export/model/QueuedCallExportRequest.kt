package cz.cvut.fit.calltracker.features.timetracking.export.model

data class QueuedCallExportRequest(
    val callLogId: String,
    val phoneNumber: String,
    val timestamp: Long,
    val durationSeconds: Long,
    val projectId: String?,
    val tagIds: List<String>,
    val description: String?
)