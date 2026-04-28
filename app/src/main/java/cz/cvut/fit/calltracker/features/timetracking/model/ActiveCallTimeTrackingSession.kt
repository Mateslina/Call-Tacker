package cz.cvut.fit.calltracker.features.timetracking.model

data class ActiveCallTimeTrackingSession(
    val timesmithEntryId: String,
    val startedAtMillis: Long,
    val projectId: String?,
    val tagIds: List<String>,
    val billable: Boolean,
    val number: String?,
    val contactLookupKey: String?,
    val shouldRestorePausedTimer: Boolean = false
)
