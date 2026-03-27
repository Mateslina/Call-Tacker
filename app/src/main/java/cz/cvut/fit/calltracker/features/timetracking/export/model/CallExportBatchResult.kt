package cz.cvut.fit.calltracker.features.timetracking.export.model

data class CallExportBatchResult(
    val exportedCallLogIds: Set<String> = emptySet(),
    val queuedCallLogIds: Set<String> = emptySet(),
    val failedCallLogIds: Set<String> = emptySet(),
    val exportedEntryIdsByCallLogId: Map<String, String> = emptyMap()
)