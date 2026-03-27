package cz.cvut.fit.calltracker.features.timetracking.export

import android.util.Log
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.domain.usecase.GetRecentCalls
import cz.cvut.fit.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class ExportedCallsSyncer @Inject constructor(
    private val getRecentCalls: GetRecentCalls,
    private val timesmithRepository: TimesmithRepository,
    private val exportedCallsStore: ExportedCallsStore
) {

    suspend fun syncRecentExportedCalls(): Int {
        if (!timesmithRepository.isLoggedIn()) return 0

        timesmithRepository.refreshTags(force = false)

        val fromInstant = Instant.now().minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
        val localCalls = loadRecentLocalCalls(
            fromEpochMillis = fromInstant.toEpochMilli()
        )
        val recentLocalCallIds = localCalls.map(CallLogEntry::id)

        if (localCalls.isEmpty()) {
            return 0
        }

        val syncTag = timesmithRepository
            .getCachedTags()
            .firstOrNull { it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true) }

        if (syncTag == null) {
            exportedCallsStore.syncRecentMappings(
                currentMappings = emptyMap(),
                recentCallLogIds = recentLocalCallIds
            )
            Log.d(TAG, "syncRecentExportedCalls: no sync tag found, cleared recent exported flags")
            return 0
        }

        val remoteEntries = loadTaggedRemoteEntries(
            tagId = syncTag.id,
            fromIso = fromInstant.toString()
        )

        val matched = if (remoteEntries.isEmpty()) {
            emptyMap()
        } else {
            matchRemoteEntriesToLocalCalls(
                localCalls = localCalls,
                remoteEntries = remoteEntries
            )
        }

        exportedCallsStore.syncRecentMappings(
            currentMappings = matched,
            recentCallLogIds = recentLocalCallIds
        )

        Log.d(
            TAG,
            "syncRecentExportedCalls: restored ${matched.size} exported calls and reconciled deletions"
        )
        return matched.size
    }

    private suspend fun loadRecentLocalCalls(
        fromEpochMillis: Long
    ): List<CallLogEntry> {
        val result = mutableListOf<CallLogEntry>()
        var offset = 0

        while (true) {
            val page = getRecentCalls(offset = offset, limit = LOCAL_PAGE_SIZE)
            if (page.isEmpty()) break

            val filteredPage = page.filter { call ->
                call.id.isNotBlank() &&
                        call.dateMillis >= fromEpochMillis &&
                        call.durationSeconds >= 1L
            }

            result += filteredPage

            val lastDateInPage = page.lastOrNull()?.dateMillis ?: break
            if (page.size < LOCAL_PAGE_SIZE || lastDateInPage < fromEpochMillis) {
                break
            }

            offset += page.size
        }

        return result
            .distinctBy { it.id }
            .sortedBy { it.dateMillis }
    }

    private suspend fun loadTaggedRemoteEntries(
        tagId: String,
        fromIso: String
    ): List<TimesmithTimeEntry> {
        val result = mutableListOf<TimesmithTimeEntry>()
        var offset = 0

        while (true) {
            val page = timesmithRepository.getTimeEntries(
                limit = REMOTE_PAGE_SIZE,
                offset = offset,
                from = fromIso,
                tagId = tagId
            )

            val entries = page.entries
            if (entries.isEmpty()) break

            result += entries

            offset += entries.size
            if (entries.size < REMOTE_PAGE_SIZE || offset >= page.total) {
                break
            }
        }

        return result
    }

    private fun matchRemoteEntriesToLocalCalls(
        localCalls: List<CallLogEntry>,
        remoteEntries: List<TimesmithTimeEntry>
    ): Map<String, String> {
        val usedLocalCallIds = mutableSetOf<String>()
        val matched = linkedMapOf<String, String>()

        remoteEntries
            .sortedBy { parseEpochMillis(it.startTime) ?: Long.MAX_VALUE }
            .forEach { remoteEntry ->
                val remoteStartMillis = parseEpochMillis(remoteEntry.startTime) ?: return@forEach
                val remoteDurationSeconds = resolveDurationSeconds(remoteEntry) ?: return@forEach
                val remoteNormalizedNumber = PhoneNumberNormalizer.normalize(remoteEntry.description)

                val timeAndDurationCandidates = localCalls.filter { localCall ->
                    localCall.id !in usedLocalCallIds &&
                            abs(localCall.dateMillis - remoteStartMillis) <= START_TIME_TOLERANCE_MILLIS &&
                            abs(localCall.durationSeconds - remoteDurationSeconds) <= DURATION_TOLERANCE_SECONDS
                }

                val finalCandidates = if (remoteNormalizedNumber != null) {
                    timeAndDurationCandidates.filter { localCall ->
                        PhoneNumberNormalizer.normalize(localCall.number) == remoteNormalizedNumber
                    }.ifEmpty {
                        timeAndDurationCandidates
                    }
                } else {
                    timeAndDurationCandidates
                }

                if (finalCandidates.size == 1) {
                    val matchedCall = finalCandidates.first()
                    usedLocalCallIds += matchedCall.id
                    matched[matchedCall.id] = remoteEntry.id
                }
            }

        return matched
    }

    private fun parseEpochMillis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
    }

    private fun resolveDurationSeconds(entry: TimesmithTimeEntry): Long? {
        entry.duration?.let { duration ->
            if (duration >= 0L) return duration
        }

        val startMillis = parseEpochMillis(entry.startTime) ?: return null
        val endMillis = parseEpochMillis(entry.endTime) ?: return null
        if (endMillis < startMillis) return null

        return (endMillis - startMillis) / 1000L
    }

    private companion object {
        private const val TAG = "ExportedCallsSyncer"
        private const val LOCAL_PAGE_SIZE = 100
        private const val REMOTE_PAGE_SIZE = 100
        private const val SYNC_WINDOW_DAYS = 90L
        private const val START_TIME_TOLERANCE_MILLIS = 1_500L
        private const val DURATION_TOLERANCE_SECONDS = 1L
        private const val CALL_TRACKER_SYNC_TAG_NAME = "CallTracker"
    }
}
