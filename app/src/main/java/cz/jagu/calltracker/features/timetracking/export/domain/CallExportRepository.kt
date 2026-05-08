package cz.jagu.calltracker.features.timetracking.export.domain

import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry
import cz.jagu.calltracker.features.timetracking.export.model.CallExportBatchResult
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import kotlinx.coroutines.flow.Flow

interface CallExportRepository {

    suspend fun exportCalls(
        calls: List<CallLogEntry>,
        projectId: String?,
        tagIds: List<String>,
        description: String?,
        billable: Boolean,
        integrationAssignments: List<TimeEntryIntegrationAssignment> = emptyList()
    ): CallExportBatchResult

    suspend fun processPendingExports(): Int

    fun observePendingCount(): Flow<Int>
}