package cz.cvut.fit.calltracker.features.timetracking.calllog

data class ResolvedCallLogEntry(
    val id: String,
    val number: String?,
    val type: Int,
    val startAtMillis: Long,
    val durationSeconds: Long,
    val displayName: String?
)