package cz.cvut.fit.calltracker.features.timetracking.export.model

data class PendingExportsSyncResult(
    val success: Int,
    val failed: Int
)