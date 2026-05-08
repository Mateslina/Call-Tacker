package cz.jagu.calltracker.features.timetracking

import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry
import cz.jagu.calltracker.features.recents.domain.usecase.GetRecentCalls
import cz.jagu.calltracker.features.timetracking.integration.toIntegrationAssignment
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberNormalizer
import cz.jagu.calltracker.features.timetracking.matcher.PhoneNumberProjectMatcher
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.plusAssign
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class CallAssignmentSyncer @Inject constructor(
    private val timesmithRepository: TimesmithRepository,
    private val getRecentCalls: GetRecentCalls,
    private val matcher: PhoneNumberProjectMatcher,
    private val assignmentResolver: TimeEntryAssignmentResolver
) {

    private val syncMutex = Mutex()

    /**
     * Full backfill sync. This is intentionally no longer used in the critical call-start path.
     * It updates one newest mapping per phone number, instead of repeatedly resolving every
     * historical time entry and causing many integration metadata calls.
     */
    suspend fun syncCallTrackerMappingsFromApi(
        forceRefresh: Boolean = true
    ): Int = syncMutex.withLock {
        if (!timesmithRepository.isLoggedIn()) return@withLock 0

        refreshBaseTimesmithCache(forceRefresh = forceRefresh)
        timesmithRepository.refreshTrackedTimeEntries(force = forceRefresh)

        val fromEpochMillis = Instant.now()
            .minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
            .toEpochMilli()

        val localCalls = loadRecentLocalCalls(fromEpochMillis = fromEpochMillis)
        if (localCalls.isEmpty()) {
            Log.d(TAG, "syncCallTrackerMappingsFromApi: no recent local calls to match")
            return@withLock 0
        }

        val entries = loadCachedRecentEntries(fromEpochMillis = fromEpochMillis)
        if (entries.isEmpty()) {
            Log.d(TAG, "syncCallTrackerMappingsFromApi: no cached CallTracker entries to match")
            return@withLock 0
        }

        val matchedPairs = matchEntriesToCalls(
            localCalls = localCalls,
            entries = entries
        )

        if (matchedPairs.isEmpty()) {
            Log.d(TAG, "syncCallTrackerMappingsFromApi: no matching call/time-entry pairs")
            return@withLock 0
        }

        val latestPairsByNumber = matchedPairs
            .mapNotNull { pair ->
                val normalizedNumber = PhoneNumberNormalizer.normalize(pair.call.number)
                    ?: return@mapNotNull null

                normalizedNumber to pair
            }
            .groupBy(
                keySelector = { it.first },
                valueTransform = { it.second }
            )
            .mapValues { (_, pairs) -> pairs.maxBy { it.call.dateMillis } }
            .values

        val integrations = runCatching {
            timesmithRepository.getCachedIntegrations()
        }.getOrDefault(emptyList())

        var savedCount = 0

        latestPairsByNumber.forEach { pair ->
            if (syncMappingFromMatchedPair(
                    pair = pair,
                    integrations = integrations,
                    logPrefix = "syncCallTrackerMappingsFromApi"
                )
            ) {
                savedCount += 1
            }
        }

        Log.d(
            TAG,
            "syncCallTrackerMappingsFromApi: updated $savedCount phone assignment mappings from CallTracker entries"
        )

        savedCount
    }

    /**
     * Fast targeted sync for one phone number. It is safe to call shortly before starting
     * an automatic call timer because it only resolves the newest matching entry for the
     * current number and at most one detailed time-entry response.
     */
    suspend fun syncLatestMappingForNumber(
        number: String?,
        forceRefresh: Boolean = true
    ): Boolean = syncMutex.withLock {
        if (!timesmithRepository.isLoggedIn()) return@withLock false

        val normalizedNumber = PhoneNumberNormalizer.normalize(number)
        if (normalizedNumber.isNullOrBlank()) return@withLock false

        refreshBaseTimesmithCache(forceRefresh = forceRefresh)
        timesmithRepository.refreshTrackedTimeEntries(force = forceRefresh)

        val fromEpochMillis = Instant.now()
            .minus(SYNC_WINDOW_DAYS, ChronoUnit.DAYS)
            .toEpochMilli()

        val localCalls = loadRecentLocalCalls(fromEpochMillis = fromEpochMillis)
            .filter { call -> PhoneNumberNormalizer.normalize(call.number) == normalizedNumber }

        if (localCalls.isEmpty()) {
            Log.d(TAG, "syncLatestMappingForNumber: no local calls for number=$normalizedNumber")
            return@withLock false
        }

        val entries = loadCachedRecentEntries(fromEpochMillis = fromEpochMillis)
            .filter { entry ->
                val remoteNumbers = extractNormalizedNumbers(entry)
                remoteNumbers.isEmpty() || normalizedNumber in remoteNumbers
            }

        if (entries.isEmpty()) {
            Log.d(TAG, "syncLatestMappingForNumber: no cached entries for number=$normalizedNumber")
            return@withLock false
        }

        val latestPair = matchEntriesToCalls(
            localCalls = localCalls,
            entries = entries
        ).maxByOrNull { it.call.dateMillis }

        if (latestPair == null) {
            Log.d(TAG, "syncLatestMappingForNumber: no matching pair for number=$normalizedNumber")
            return@withLock false
        }

        val integrations = runCatching {
            timesmithRepository.getCachedIntegrations()
        }.getOrDefault(emptyList())

        syncMappingFromMatchedPair(
            pair = latestPair,
            integrations = integrations,
            logPrefix = "syncLatestMappingForNumber"
        )
    }

    private suspend fun refreshBaseTimesmithCache(
        forceRefresh: Boolean
    ) {
        runCatching {
            timesmithRepository.refreshProjects(force = false)
        }.onFailure { throwable ->
            Log.w(TAG, "Could not refresh Timesmith projects while syncing mappings", throwable)
        }

        runCatching {
            timesmithRepository.refreshTags(force = forceRefresh)
        }.onFailure { throwable ->
            Log.w(TAG, "Could not refresh Timesmith tags while syncing mappings", throwable)
        }

        runCatching {
            timesmithRepository.refreshIntegrations(force = forceRefresh)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not refresh integrations while syncing mappings, using cached integration mappings",
                throwable
            )
        }
    }

    private suspend fun loadCachedRecentEntries(
        fromEpochMillis: Long
    ): List<TimesmithTimeEntry> {
        return timesmithRepository.observeTrackedTimeEntries()
            .first()
            .filter { entry ->
                entry.id.isNotBlank() &&
                        (parseEpochMillis(entry.startTime) ?: Long.MIN_VALUE) >= fromEpochMillis
            }
    }

    private suspend fun syncMappingFromMatchedPair(
        pair: MatchedCallTimeEntry,
        integrations: List<TimesmithIntegrationAdapter>,
        logPrefix: String
    ): Boolean {
        val detailedEntry = loadDetailedEntryOrFallback(pair.entry)

        val resolvedLinks = resolveIntegrationAssignmentsForEntry(
            entry = detailedEntry,
            integrations = integrations
        )

        if (resolvedLinks.fromEntryLinks && resolvedLinks.assignments.isNotEmpty()) {
            matcher.rememberLastIntegrationAssignmentsForNumber(
                number = pair.call.number,
                assignments = resolvedLinks.assignments
            )
        }

        val resolvedAssignment = assignmentResolver.resolveForSelectedAssignment(
            projectId = detailedEntry.projectId,
            tagIds = detailedEntry.safeTagIds,
            billable = detailedEntry.billable,
            explicitIntegrationAssignments = resolvedLinks.assignments
        )

        matcher.saveMapping(
            number = pair.call.number,
            projectId = resolvedAssignment.projectId,
            tagIds = resolvedAssignment.safeTagIds,
            billable = resolvedAssignment.billable,
            integrationAssignments = resolvedAssignment.safeIntegrationAssignments
        )

        Log.d(
            TAG,
            "$logPrefix: saved mapping for callLogId=${pair.call.id}, timeEntryId=${detailedEntry.id}, " +
                    "projectId=${resolvedAssignment.projectId}, tagIds=${resolvedAssignment.safeTagIds}, " +
                    "integrationAssignments=${resolvedAssignment.safeIntegrationAssignments.size}"
        )

        return true
    }

    private suspend fun loadDetailedEntryOrFallback(
        entry: TimesmithTimeEntry
    ): TimesmithTimeEntry {
        /*
         * Always prefer the detail endpoint here. The list cache can contain an older
         * project link while the user has already changed the entry in Timesmith UI
         * to a concrete Redmine issue/task. Timesmith displays the integration target
         * from the entry links, so this sync path must read the current server-side
         * links before saving the phone-number mapping.
         */
        return runCatching {
            timesmithRepository.getTimeEntry(entry.id)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "syncCallTrackerMappingsFromApi: failed to load detailed time entry id=${entry.id}, using cached entry",
                throwable
            )
        }.getOrDefault(entry)
    }

    private suspend fun resolveIntegrationAssignmentsForEntry(
        entry: TimesmithTimeEntry,
        integrations: List<TimesmithIntegrationAdapter>
    ): EntryIntegrationAssignments {
        val assignmentsFromLinks = entry.links
            .mapNotNull { link ->
                val fallbackIntegrationId = findIntegrationIdForInstance(
                    instanceId = link.instanceId,
                    integrations = integrations
                )

                link.toIntegrationAssignment(
                    fallbackIntegrationId = fallbackIntegrationId
                )
            }
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }

        if (assignmentsFromLinks.isNotEmpty()) {
            Log.d(
                TAG,
                "Resolved integration assignments from entry links: " +
                        "timeEntryId=${entry.id}, " +
                        "count=${assignmentsFromLinks.size}, " +
                        "hasIssue=${assignmentsFromLinks.any { it.hasIssueTarget }}, " +
                        "assignments=${assignmentsFromLinks.joinToString { assignment ->
                            "${assignment.linkType}:${assignment.remoteIssueId ?: assignment.remoteProjectId}:${assignment.remoteIssueKey ?: assignment.remoteProjectKey}"
                        }}"
            )

            return EntryIntegrationAssignments(
                assignments = assignmentsFromLinks,
                fromEntryLinks = true
            )
        }

        Log.d(
            TAG,
            "No integration links found on time entry; falling back to project/tag mappings: " +
                    "timeEntryId=${entry.id}, " +
                    "hasExplicitLinksPayload=${entry.hasExplicitLinksPayload}"
        )

        return EntryIntegrationAssignments(
            assignments = assignmentResolver.resolveForSelectedAssignment(
                projectId = entry.projectId,
                tagIds = entry.safeTagIds,
                billable = entry.billable,
                explicitIntegrationAssignments = emptyList()
            ).safeIntegrationAssignments,
            fromEntryLinks = false
        )
    }

    private fun findIntegrationIdForInstance(
        instanceId: String,
        integrations: List<TimesmithIntegrationAdapter>
    ): String? {
        if (instanceId.isBlank()) return null

        return integrations.firstOrNull { adapter ->
            adapter.instances.any { instance ->
                instance.instanceId == instanceId
            }
        }?.id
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
            usedCallIds += candidate.call.id
            usedEntryIds += candidate.entry.id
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

    private data class EntryIntegrationAssignments(
        val assignments: List<TimeEntryIntegrationAssignment>,
        val fromEntryLinks: Boolean
    )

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
