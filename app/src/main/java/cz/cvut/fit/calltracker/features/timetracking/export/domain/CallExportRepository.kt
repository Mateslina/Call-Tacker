package cz.cvut.fit.calltracker.features.timetracking.export.domain

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.export.model.CallExportBatchResult
import kotlinx.coroutines.flow.Flow

interface CallExportRepository {

    suspend fun exportCalls(
        calls: List<CallLogEntry>,
        projectId: String?,
        tagIds: List<String>,
        description: String?,
        billable: Boolean
    ): CallExportBatchResult

    suspend fun processPendingExports(): Int

    fun observePendingCount(): Flow<Int>
}