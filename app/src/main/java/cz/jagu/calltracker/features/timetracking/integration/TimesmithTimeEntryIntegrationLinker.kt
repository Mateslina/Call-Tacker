package cz.jagu.calltracker.features.timetracking.integration

import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton
import retrofit2.HttpException

@Singleton
class TimesmithTimeEntryIntegrationLinker @Inject constructor(
    private val timesmithRepository: TimesmithRepository
) {

    suspend fun upsertLinks(
        timeEntryId: String,
        assignments: List<TimeEntryIntegrationAssignment>
    ): LinkResult {
        val cleanedAssignments = assignments
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
            .let(::collapseAssignmentsPerIntegrationInstance)

        if (timeEntryId.isBlank()) {
            return LinkResult(
                linkedCount = 0,
                skippedCount = 0,
                failedAssignments = cleanedAssignments.filter { it.canCreateTimeEntryLink }
            )
        }

        if (cleanedAssignments.isEmpty()) {
            return LinkResult()
        }

        var linkedCount = 0
        var skippedCount = 0
        val failed = mutableListOf<TimeEntryIntegrationAssignment>()

        cleanedAssignments.forEach { assignment ->
            val request = assignment.toLinkRequestOrNull()

            if (request == null) {
                skippedCount += 1

                Log.d(
                    TAG,
                    "Skipping integration link because assignment is incomplete for API link: " +
                            "timeEntryId=$timeEntryId, " +
                            "instanceId=${assignment.instanceId}, " +
                            "integrationId=${assignment.integrationId}, " +
                            "remoteProjectId=${assignment.remoteProjectId}, " +
                            "remoteProjectKey=${assignment.remoteProjectKey}, " +
                            "remoteProjectName=${assignment.remoteProjectName}, " +
                            "remoteProjectUrl=${assignment.remoteProjectUrl}, " +
                            "remoteActivityId=${assignment.remoteActivityId}, " +
                            "remoteIssueId=${assignment.remoteIssueId}, " +
                            "linkType=${assignment.linkType}"
                )
                return@forEach
            }

            Log.d(
                TAG,
                "Trying to upsert integration link: " +
                        "timeEntryId=$timeEntryId, " +
                        "instanceId=${assignment.instanceId}, " +
                        "integrationId=${assignment.integrationId}, " +
                        "linkType=${request.linkType}, " +
                        "externalIssueId=${request.externalIssueId}, " +
                        "externalIssueKey=${request.externalIssueKey}, " +
                        "externalIssueTitle=${request.externalIssueTitle}, " +
                        "externalIssueUrl=${request.externalIssueUrl}, " +
                        "externalProjectName=${request.externalProjectName}, " +
                        "activityId=${request.activityId}"
            )

            runCatching {
                timesmithRepository.upsertTimeEntryLink(
                    timeEntryId = timeEntryId,
                    instanceId = assignment.instanceId,
                    request = request
                )
            }.onSuccess {
                linkedCount += 1

                Log.d(
                    TAG,
                    "Integration link upserted: " +
                            "timeEntryId=$timeEntryId, " +
                            "instanceId=${assignment.instanceId}, " +
                            "integrationId=${assignment.integrationId}, " +
                            "linkType=${request.linkType}, " +
                            "externalIssueId=${request.externalIssueId}"
                )
            }.onFailure { throwable ->
                failed += assignment

                val httpErrorBody = if (throwable is HttpException) {
                    runCatching {
                        throwable.response()?.errorBody()?.string()
                    }.getOrNull()
                } else {
                    null
                }

                Log.w(
                    TAG,
                    "Failed to upsert integration link: " +
                            "timeEntryId=$timeEntryId, " +
                            "instanceId=${assignment.instanceId}, " +
                            "integrationId=${assignment.integrationId}, " +
                            "remoteProjectId=${assignment.remoteProjectId}, " +
                            "remoteProjectKey=${assignment.remoteProjectKey}, " +
                            "remoteProjectName=${assignment.remoteProjectName}, " +
                            "remoteProjectUrl=${assignment.remoteProjectUrl}, " +
                            "remoteActivityId=${assignment.remoteActivityId}, " +
                            "remoteIssueId=${assignment.remoteIssueId}, " +
                            "remoteIssueKey=${assignment.remoteIssueKey}, " +
                            "linkType=${request.linkType}, " +
                            "httpErrorBody=$httpErrorBody",
                    throwable
                )
            }
        }

        return LinkResult(
            linkedCount = linkedCount,
            skippedCount = skippedCount,
            failedAssignments = failed
        )
    }

    private fun collapseAssignmentsPerIntegrationInstance(
        assignments: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        return IntegrationAssignmentMerger.collapseCurrentBatch(assignments)
    }

    private fun mergeAssignmentMetadata(
        primary: TimeEntryIntegrationAssignment,
        fallbacks: List<TimeEntryIntegrationAssignment>
    ): TimeEntryIntegrationAssignment {
        val projectFallback = fallbacks.firstOrNull { it.hasProjectTarget }
        val activityFallback = fallbacks.firstOrNull { it.hasActivityTarget }

        return primary.copy(
            remoteProjectId = primary.remoteProjectId ?: projectFallback?.remoteProjectId,
            remoteProjectKey = primary.remoteProjectKey ?: projectFallback?.remoteProjectKey,
            remoteProjectName = primary.remoteProjectName ?: projectFallback?.remoteProjectName,
            remoteProjectUrl = primary.remoteProjectUrl ?: projectFallback?.remoteProjectUrl,
            remoteActivityId = primary.remoteActivityId ?: activityFallback?.remoteActivityId ?: projectFallback?.remoteActivityId,
            remoteActivityName = primary.remoteActivityName ?: activityFallback?.remoteActivityName ?: projectFallback?.remoteActivityName
        )
    }

    data class LinkResult(
        val linkedCount: Int = 0,
        val skippedCount: Int = 0,
        val failedAssignments: List<TimeEntryIntegrationAssignment> = emptyList()
    ) {
        val hasFailures: Boolean
            get() = failedAssignments.isNotEmpty()
    }

    private companion object {
        private const val TAG = "TimeEntryLinker"
    }
}