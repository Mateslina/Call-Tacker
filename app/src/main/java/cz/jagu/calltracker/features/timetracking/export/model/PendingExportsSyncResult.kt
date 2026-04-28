package cz.jagu.calltracker.features.timetracking.export.model

data class PendingExportsSyncResult(
    val success: Int,
    val failed: Int
)