package cz.jagu.calltracker.features.timetracking

import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry
import cz.jagu.calltracker.features.recents.domain.usecase.GetRecentCalls
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlin.collections.plusAssign

@Singleton
class CallAssignmentSyncer @Inject constructor(
    private val timesmithRepository: TimesmithRepository,
    private val getRecentCalls: GetRecentCalls,
    private val matcher: PhoneNumberProjectMatcher
) {

    suspend fun syncCallTrackerMappingsFromApi(
        forceRefresh: Boolean = true
    ): Int {
        if (!timesmithRepository.isLoggedIn()) return 0

        timesmithRepository.refreshProjects(force = false)
        timesmithRepository.refreshTags(force = true)
        timesmithRepository.refreshTrackedTimeEntries(force = forceRefresh)

        val fromEpochMillis = Instant.now()
            .minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
            .toEpochMilli()

        val localCalls = loadRecentLocalCalls(fromEpochMillis = fromEpochMillis)
        if (localCalls.isEmpty()) {
            Log.d(TAG, "syncCallTrackerMappingsFromApi: no recent local calls to match")
            return 0
        }

        val entries = timesmithRepository.observeTrackedTimeEntries()
            .first()
            .filter { entry ->
                entry.id.isNotBlank() &&
                        (parseEpochMillis(entry.startTime) ?: Long.MIN_VALUE) >= fromEpochMillis
            }

        if (entries.isEmpty()) {
            Log.d(TAG, "syncCallTrackerMappingsFromApi: no cached CallTracker entries to match")
            return 0
        }

        val matchedPairs = matchEntriesToCalls(
            localCalls = localCalls,
            entries = entries
        )

        matchedPairs.forEach { pair ->
            matcher.saveMapping(
                number = pair.call.number,
                projectId = pair.entry.projectId,
                tagIds = pair.entry.safeTagIds,
                billable = pair.entry.billable
            )
        }

        Log.d(
            TAG,
            "syncCallTrackerMappingsFromApi: updated ${matchedPairs.size} phone assignment mappings from CallTracker entries"
        )

        return matchedPairs.size
    }

    private suspend fun loadRecentLocalCalls(
        fromEpochMillis: Long
    ): List<CallLogEntry> {
        val result = mutableListOf<CallLogEntry>()
        var offset = 0

        while (true) {
            val page = getRecentCalls(
                offset = offset,
                limit = LOCAL_PAGE_SIZE,
                forceRefresh = false
            )

            if (page.isEmpty()) break

            result += page.filter { call ->
                call.id.isNotBlank() &&
                        call.dateMillis >= fromEpochMillis &&
                        call.durationSeconds >= 1L
            }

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

    private fun matchEntriesToCalls(
        localCalls: List<CallLogEntry>,
        entries: List<TimesmithTimeEntry>
    ): List<MatchedCallTimeEntry> {
        if (localCalls.isEmpty() || entries.isEmpty()) return emptyList()

        val usedCallIds = mutableSetOf<String>()
        val usedEntryIds = mutableSetOf<String>()
        val matchedPairs = mutableListOf<MatchedCallTimeEntry>()

        val candidates = buildList {
            entries.forEach { entry ->
                localCalls.forEach { call ->
                    val score = calculateMatchScore(call, entry) ?: return@forEach
                    add(EntryCallCandidate(call = call, entry = entry, score = score))
                }
            }
        }.sortedBy { it.score }

        candidates.forEach { candidate ->
            if (candidate.call.id in usedCallIds || candidate.entry.id in usedEntryIds) {
                return@forEach
            }

            matchedPairs += MatchedCallTimeEntry(
                call = candidate.call,
                entry = candidate.entry
            )
            usedCallIds plusAssign candidate.call.id
            usedEntryIds plusAssign candidate.entry.id
        }

        return matchedPairs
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
        return extractNormalizedNumbersFromText(entry.description)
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

    private data class MatchedCallTimeEntry(
        val call: CallLogEntry,
        val entry: TimesmithTimeEntry
    )

    private data class EntryCallCandidate(
        val call: CallLogEntry,
        val entry: TimesmithTimeEntry,
        val score: Long
    )

    private companion object {
        private const val TAG = "CallAssignmentSyncer"
        private const val LOCAL_PAGE_SIZE = 100
        private const val SYNC_WINDOW_DAYS = 90L
        private const val START_TIME_TOLERANCE_MILLIS = 15_000L
        private const val DURATION_TOLERANCE_SECONDS = 15L
        private const val NUMBER_UNKNOWN_PENALTY = 5_000L
        private const val NUMBER_MISMATCH_PENALTY = 100_000L
        private val PHONE_PATTERN = Regex("""\+?\d[\d\s().-]{5,}\d""")
    }
}
