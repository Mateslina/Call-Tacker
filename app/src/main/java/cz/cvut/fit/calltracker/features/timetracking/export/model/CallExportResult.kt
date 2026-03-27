package cz.cvut.fit.calltracker.features.timetracking.export.model

data class CallExportResult(
    val exported: Int = 0,
    val queued: Int = 0,
    val failed: Int = 0
)