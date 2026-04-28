package cz.cvut.fit.calltracker.features.timetracking.export.data

import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.local.PendingTimesmithExportDao
import cz.cvut.fit.calltracker.core.timesmith.local.PendingTimesmithExportEntity
import cz.cvut.fit.calltracker.core.timesmith.local.PendingTimesmithExportStatus
import cz.cvut.fit.calltracker.core.timesmith.local.TimesmithPendingExportJson
import cz.cvut.fit.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_COLOR
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import cz.cvut.fit.calltracker.features.timetracking.CallAssignmentSyncer
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
import cz.cvut.fit.calltracker.features.timetracking.export.model.CallExportBatchResult
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException

@Singleton
class CallExportRepositoryImpl @Inject constructor(
    private val timesmithRepository: TimesmithRepository,
    private val pendingExportDao: PendingTimesmithExportDao,
    private val pendingExportJson: TimesmithPendingExportJson,
    private val exportedCallsStore: ExportedCallsStore,
    private val matcher: PhoneNumberProjectMatcher,
    private val callAssignmentSyncer: CallAssignmentSyncer
) : CallExportRepository {

    override suspend fun exportCalls(
        calls: List<CallLogEntry>,
        projectId: String?,
        tagIds: List<String>,
        description: String?,
        billable: Boolean
    ): CallExportBatchResult {
        if (calls.isEmpty()) {
            return CallExportBatchResult()
        }

        val normalizedTagIds = prepareTagIdsForExport(tagIds)

        val exportedCallLogIds = linkedSetOf<String>()
        val queuedCallLogIds = linkedSetOf<String>()
        val failedCallLogIds = linkedSetOf<String>()
        val exportedEntryIdsByCallLogId = linkedMapOf<String, String>()

        calls.forEach { call ->
            val request = call.toCreateRequest(
                projectId = projectId,
                tagIds = normalizedTagIds,
                description = description,
                billable = billable
            )

            try {
                val created = timesmithRepository.createTimeEntry(request)

                exportedCallLogIds += call.id
                exportedEntryIdsByCallLogId[call.id] = created.id
            } catch (throwable: Exception) {
                if (shouldQueue(throwable)) {
                    val queued = enqueueCallExport(
                        call = call,
                        request = request
                    )

                    if (queued) {
                        queuedCallLogIds += call.id
                    } else {
                        failedCallLogIds += call.id
                    }
                } else {
                    Log.e(
                        TAG,
                        "Export failed permanently for callLogId=${call.id}",
                        throwable
                    )
                    failedCallLogIds += call.id
                }
            }
        }

        if (exportedEntryIdsByCallLogId.isNotEmpty()) {
            exportedCallsStore.markExported(exportedEntryIdsByCallLogId)
        }

        return CallExportBatchResult(
            exportedCallLogIds = exportedCallLogIds,
            queuedCallLogIds = queuedCallLogIds,
            failedCallLogIds = failedCallLogIds,
            exportedEntryIdsByCallLogId = exportedEntryIdsByCallLogId
        )
    }

    override suspend fun processPendingExports(): Int {
        runCatching {
            callAssignmentSyncer.syncCallTrackerMappingsFromApi(forceRefresh = true)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not sync CallTracker mappings before processing pending exports, using stored local values",
                throwable
            )
        }

        val pendingItems = pendingExportDao.getPendingOrFailed()
        var successCount = 0

        pendingItems.forEach { item ->
            pendingExportDao.updateState(
                id = item.id,
                status = PendingTimesmithExportStatus.PROCESSING,
                retryCount = item.retryCount,
                lastErrorMessage = null
            )

            val storedTagIds = pendingExportJson.decodeTagIds(item.tagIdsJson)

            val resolvedMapping = try {
                matcher.resolveForNumber(item.number)
            } catch (throwable: Throwable) {
                Log.w(
                    TAG,
                    "Failed to resolve mapping for pending export callLogId=${item.callLogId}, using stored values",
                    throwable
                )
                null
            }

            val effectiveProjectId = resolvedMapping?.projectId ?: item.projectId
            val effectiveBillable = resolvedMapping?.billable ?: item.billable
            val effectiveTagIds = prepareTagIdsForExport(
                resolvedMapping?.tagIds ?: storedTagIds
            )

            val request = UpdateTimesmithTimeEntryRequest(
                description = item.description,
                billable = effectiveBillable,
                startTime = item.startTime,
                endTime = item.endTime,
                projectId = effectiveProjectId,
                tagIds = effectiveTagIds
            )

            try {
                val created = timesmithRepository.createTimeEntry(request)
                pendingExportDao.deleteById(item.id)
                exportedCallsStore.markExported(item.callLogId, created.id)
                successCount++

                Log.d(
                    TAG,
                    "Pending export processed with resolved mapping: callLogId=${item.callLogId}, projectId=$effectiveProjectId, tagIds=$effectiveTagIds, billable=$effectiveBillable"
                )
            } catch (throwable: Exception) {
                val nextRetryCount = item.retryCount + 1
                val message = throwable.message?.take(MAX_ERROR_LENGTH)

                pendingExportDao.updateState(
                    id = item.id,
                    status = PendingTimesmithExportStatus.FAILED,
                    retryCount = nextRetryCount,
                    lastErrorMessage = message
                )

                Log.e(
                    TAG,
                    "Pending export retry failed for callLogId=${item.callLogId}",
                    throwable
                )
            }
        }

        return successCount
    }

    override fun observePendingCount(): Flow<Int> {
        return pendingExportDao.observePendingCount()
    }

    private suspend fun prepareTagIdsForExport(tagIds: List<String>): List<String> {
        val cleaned = tagIds
            .filter { it.isNotBlank() }
            .distinct()
            .toMutableList()

        val requiredSyncTagId = try {
            ensureRequiredSyncTagId()
        } catch (_: Throwable) {
            cachedRequiredSyncTagIdOrNull()
        }

        if (!requiredSyncTagId.isNullOrBlank() && requiredSyncTagId !in cleaned) {
            cleaned.add(requiredSyncTagId)
        }

        return cleaned
    }

    private suspend fun ensureRequiredSyncTagId(): String {
        timesmithRepository.refreshTags(force = false)

        timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it.id }

        timesmithRepository.refreshTags(force = true)

        timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.let { return it.id }

        val created = timesmithRepository.createTag(
            name = CALL_TRACKER_SYNC_TAG_NAME,
            color = CALL_TRACKER_SYNC_TAG_COLOR
        )

        timesmithRepository.refreshTags(force = true)
        return created.id
    }

    private suspend fun cachedRequiredSyncTagIdOrNull(): String? {
        return timesmithRepository.getCachedTags().firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.id
    }

    private suspend fun enqueueCallExport(
        call: CallLogEntry,
        request: UpdateTimesmithTimeEntryRequest
    ): Boolean {
        val dedupeKey = buildDedupeKey(call)

        val existing = pendingExportDao.getByDedupeKey(dedupeKey)
        if (existing != null) {
            Log.d(TAG, "Pending export already exists for dedupeKey=$dedupeKey")
            return true
        }

        val entity = PendingTimesmithExportEntity(
            dedupeKey = dedupeKey,
            callLogId = call.id,
            number = call.number,
            displayName = call.displayName,
            description = request.description,
            startTime = request.startTime,
            endTime = request.endTime,
            durationSeconds = call.durationSeconds.coerceAtLeast(0L),
            projectId = request.projectId,
            tagIdsJson = pendingExportJson.encodeTagIds(request.tagIds),
            billable = request.billable,
            createdAtEpochMillis = System.currentTimeMillis(),
            status = PendingTimesmithExportStatus.PENDING,
            retryCount = 0,
            lastErrorMessage = null
        )

        val insertedId = pendingExportDao.insert(entity)
        return insertedId != -1L
    }

    private fun buildDedupeKey(call: CallLogEntry): String {
        return listOf(
            call.id,
            call.number.trim(),
            call.dateMillis.toString(),
            call.durationSeconds.toString()
        ).joinToString("|")
    }

    private fun shouldQueue(throwable: Exception): Boolean {
        return when (throwable) {
            is IOException -> true
            is HttpException -> {
                val code = throwable.code()
                code == 408 || code == 429 || code >= 500
            }
            else -> false
        }
    }

    private fun CallLogEntry.toCreateRequest(
        projectId: String?,
        tagIds: List<String>,
        description: String?,
        billable: Boolean
    ): UpdateTimesmithTimeEntryRequest {
        val safeStartMillis = dateMillis.coerceAtLeast(0L)
        val safeEndMillis = (
                safeStartMillis + durationSeconds.coerceAtLeast(0L) * 1000L
                ).coerceAtLeast(safeStartMillis)

        return UpdateTimesmithTimeEntryRequest(
            description = description
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: buildDefaultDescription(this),
            billable = billable,
            startTime = Instant.ofEpochMilli(safeStartMillis).toString(),
            endTime = Instant.ofEpochMilli(safeEndMillis).toString(),
            projectId = projectId,
            tagIds = tagIds
        )
    }

    private fun buildDefaultDescription(call: CallLogEntry): String {
        return when {
            !call.displayName.isNullOrBlank() -> "Call - ${call.displayName}"
            call.number.isNotBlank() -> "Call - ${call.number}"
            else -> "Call"
        }
    }

    private companion object {
        private const val TAG = "CallExportRepository"
        private const val MAX_ERROR_LENGTH = 500
    }
}
