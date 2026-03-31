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
import kotlinx.coroutines.flow.first

@Singleton
class ExportedCallsSyncer @Inject constructor(
    private val getRecentCalls: GetRecentCalls,
    private val timesmithRepository: TimesmithRepository,
    private val exportedCallsStore: ExportedCallsStore
) {

    suspend fun syncRecentExportedCalls(
        localCalls: List<CallLogEntry>? = null
    ): Int {
        if (!timesmithRepository.isLoggedIn()) return 0

        timesmithRepository.refreshTags(force = false)

        val fromInstant = Instant.now().minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
        val recentLocalCalls = sanitizeLocalCalls(
            localCalls = localCalls,
            fromEpochMillis = fromInstant.toEpochMilli()
        )
        val recentLocalCallIds = recentLocalCalls.map(CallLogEntry::id)

        if (recentLocalCalls.isEmpty()) {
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

        val matched = matchEntriesToCalls(
            localCalls = recentLocalCalls,
            entries = remoteEntries
        )

        val reconciledMappings = buildAuthoritativeMappings(
            localCalls = recentLocalCalls,
            matchedMappings = matched,
            remoteEntries = remoteEntries
        )

        exportedCallsStore.syncRecentMappings(
            currentMappings = reconciledMappings,
            recentCallLogIds = recentLocalCallIds
        )

        Log.d(
            TAG,
            "syncRecentExportedCalls: restored ${reconciledMappings.size} exported calls and reconciled deletions"
        )
        return reconciledMappings.size
    }

    suspend fun reconcileRecentExportedCallsFromCache(
        localCalls: List<CallLogEntry>? = null
    ): Int {
        if (!timesmithRepository.isLoggedIn()) return 0

        val fromEpochMillis = Instant.now()
            .minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
            .toEpochMilli()

        val recentLocalCalls = sanitizeLocalCalls(
            localCalls = localCalls,
            fromEpochMillis = fromEpochMillis
        )
        if (recentLocalCalls.isEmpty()) {
            return 0
        }

        val cachedEntries = timesmithRepository.observeTrackedTimeEntries()
            .first()
            .filter { it.id.isNotBlank() }

        if (cachedEntries.isEmpty()) {
            return 0
        }

        val matched = matchEntriesToCalls(
            localCalls = recentLocalCalls,
            entries = cachedEntries
        )

        if (matched.isEmpty()) {
            return 0
        }

        val newMappings = linkedMapOf<String, String>()
        matched.forEach { (callLogId, timeEntryId) ->
            val existingTimeEntryId = exportedCallsStore.getExportedTimeEntryId(callLogId)
            if (existingTimeEntryId.isNullOrBlank() || existingTimeEntryId != timeEntryId) {
                newMappings[callLogId] = timeEntryId
            }
        }

        if (newMappings.isNotEmpty()) {
            exportedCallsStore.markExported(newMappings)
        }

        Log.d(
            TAG,
            "reconcileRecentExportedCallsFromCache: restored ${newMappings.size} missing exported mappings from local cache"
        )
        return newMappings.size
    }

    private suspend fun sanitizeLocalCalls(
        localCalls: List<CallLogEntry>?,
        fromEpochMillis: Long
    ): List<CallLogEntry> {
        val source = localCalls ?: loadRecentLocalCalls(fromEpochMillis = fromEpochMillis)

        return source
            .asSequence()
            .filter { call ->
                call.id.isNotBlank() &&
                        call.dateMillis >= fromEpochMillis &&
                        call.durationSeconds >= 1L
            }
            .distinctBy { it.id }
            .sortedBy { it.dateMillis }
            .toList()
    }

    private suspend fun loadRecentLocalCalls(
        fromEpochMillis: Long
    ): List<CallLogEntry> {
        val result = mutableListOf<CallLogEntry>()
        var offset = 0

        while (true) {
            val page = getRecentCalls(offset = offset, limit = LOCAL_PAGE_SIZE, forceRefresh = false)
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

    private fun matchEntriesToCalls(
        localCalls: List<CallLogEntry>,
        entries: List<TimesmithTimeEntry>
    ): Map<String, String> {
        if (localCalls.isEmpty() || entries.isEmpty()) {
            return emptyMap()
        }

        val entryById = entries.associateBy { it.id }
        val matched = linkedMapOf<String, String>()
        val usedCallIds = mutableSetOf<String>()
        val usedEntryIds = mutableSetOf<String>()

        localCalls.forEach { call ->
            val existingTimeEntryId = exportedCallsStore.getExportedTimeEntryId(call.id)
                ?.trim()
                .orEmpty()

            if (existingTimeEntryId.isBlank()) return@forEach

            val existingEntry = entryById[existingTimeEntryId] ?: return@forEach
            val score = calculateMatchScore(call, existingEntry) ?: return@forEach

            matched[call.id] = existingEntry.id
            usedCallIds += call.id
            usedEntryIds += existingEntry.id

            Log.d(
                TAG,
                "matchEntriesToCalls: preserved existing mapping callLogId=${call.id}, timeEntryId=${existingEntry.id}, score=$score"
            )
        }

        val candidates = buildList {
            entries.forEach { entry ->
                if (entry.id in usedEntryIds) return@forEach

                localCalls.forEach { call ->
                    if (call.id in usedCallIds) return@forEach

                    val score = calculateMatchScore(call, entry) ?: return@forEach
                    add(EntryCallCandidate(call.id, entry.id, score))
                }
            }
        }.sortedBy { it.score }

        candidates.forEach { candidate ->
            if (candidate.callLogId in usedCallIds || candidate.timeEntryId in usedEntryIds) {
                return@forEach
            }

            matched[candidate.callLogId] = candidate.timeEntryId
            usedCallIds += candidate.callLogId
            usedEntryIds += candidate.timeEntryId
        }

        return matched
    }

    private suspend fun buildAuthoritativeMappings(
        localCalls: List<CallLogEntry>,
        matchedMappings: Map<String, String>,
        remoteEntries: List<TimesmithTimeEntry>
    ): Map<String, String> {
        val remoteEntryIds = remoteEntries
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        val cachedTrackedEntryIds = timesmithRepository.observeTrackedTimeEntries()
            .first()
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        val reconciled = linkedMapOf<String, String>()

        localCalls.forEach { call ->
            val matchedTimeEntryId = matchedMappings[call.id]
            if (!matchedTimeEntryId.isNullOrBlank()) {
                reconciled[call.id] = matchedTimeEntryId
                return@forEach
            }

            val existingTimeEntryId = exportedCallsStore.getExportedTimeEntryId(call.id)
                ?.trim()
                .orEmpty()

            if (
                existingTimeEntryId.isNotBlank() &&
                (existingTimeEntryId in remoteEntryIds || existingTimeEntryId in cachedTrackedEntryIds)
            ) {
                reconciled[call.id] = existingTimeEntryId
            }
        }

        return reconciled
    }

    private fun calculateMatchScore(
        call: CallLogEntry,
        entry: TimesmithTimeEntry
    ): Long? {
        val remoteStartMillis = parseEpochMillis(entry.startTime) ?: return null
        val remoteDurationSeconds = resolveDurationSeconds(entry) ?: return null

        val startDiff = abs(call.dateMillis - remoteStartMillis)
        if (startDiff > START_TIME_TOLERANCE_MILLIS) {
            return null
        }

        val durationDiff = abs(call.durationSeconds - remoteDurationSeconds)
        if (durationDiff > DURATION_TOLERANCE_SECONDS) {
            return null
        }

        val localNumber = PhoneNumberNormalizer.normalize(call.number)
        val remoteNumbers = extractNormalizedNumbers(entry)

        if (remoteNumbers.isNotEmpty() && localNumber != null && localNumber !in remoteNumbers) {
            return null
        }

        val numberPenalty = when {
            localNumber == null -> 0L
            remoteNumbers.isEmpty() -> NUMBER_UNKNOWN_PENALTY
            localNumber in remoteNumbers -> 0L
            else -> NUMBER_MISMATCH_PENALTY
        }

        return startDiff + (durationDiff * 1_000L) + numberPenalty
    }

    private fun extractNormalizedNumbers(entry: TimesmithTimeEntry): Set<String> {
        return buildSet {
            extractNormalizedNumbersFromText(entry.description).forEach(::add)
        }
    }

    private fun extractNormalizedNumbersFromText(text: String?): Set<String> {
        if (text.isNullOrBlank()) return emptySet()

        return PHONE_PATTERN.findAll(text)
            .mapNotNull { match -> PhoneNumberNormalizer.normalize(match.value) }
            .toSet()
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

    private data class EntryCallCandidate(
        val callLogId: String,
        val timeEntryId: String,
        val score: Long
    )

    private companion object {
        private const val TAG = "ExportedCallsSyncer"
        private const val LOCAL_PAGE_SIZE = 100
        private const val REMOTE_PAGE_SIZE = 100
        private const val SYNC_WINDOW_DAYS = 90L
        private const val START_TIME_TOLERANCE_MILLIS = 15_000L
        private const val DURATION_TOLERANCE_SECONDS = 15L
        private const val NUMBER_UNKNOWN_PENALTY = 5_000L
        private const val NUMBER_MISMATCH_PENALTY = 100_000L
        private const val CALL_TRACKER_SYNC_TAG_NAME = "CallTracker"
        private val PHONE_PATTERN = Regex("""\+?\d[\d\s().-]{5,}\d""")
    }
}
