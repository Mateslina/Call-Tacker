package cz.cvut.fit.calltracker.features.timetracking.model

data class PausedTimerSnapshot(
    val description: String,
    val billable: Boolean,
    val projectId: String?,
    val tagIds: List<String>
)