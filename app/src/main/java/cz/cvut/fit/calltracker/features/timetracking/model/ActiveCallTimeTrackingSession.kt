package cz.cvut.fit.calltracker.features.timetracking.model

data class ActiveCallTimeTrackingSession(
    val timesmithEntryId: String,
    val startedAtMillis: Long
)