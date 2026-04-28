package cz.jagu.calltracker.core.timesmith.data

import android.util.Log
import cz.jagu.calltracker.core.timesmith.api.TimesmithApiDescription
import cz.jagu.calltracker.core.timesmith.auth.TimesmithAccessTokenStore
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.local.TimesmithCacheMetadataEntity
import cz.jagu.calltracker.core.timesmith.local.TimesmithCachePolicy
import cz.jagu.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryTagCrossRefEntity
import cz.jagu.calltracker.core.timesmith.local.toDomain
import cz.jagu.calltracker.core.timesmith.local.toEntity
import cz.jagu.calltracker.core.timesmith.model.CreateTimesmithTagRequest
import cz.jagu.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithTag
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.TimesmithUser
import cz.jagu.calltracker.core.timesmith.model.UpdateTimesmithTimeEntryRequest
import cz.jagu.calltracker.features.timetracking.export.ExportedCallsStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Singleton
class TimesmithRepositoryImpl @Inject constructor(
    private val api: TimesmithApiDescription,
    private val tokenStore: TimesmithAccessTokenStore,
    private val metadataDao: TimesmithMetadataDao,
    private val timeEntryDao: TimesmithTimeEntryDao,
    private val cachePolicy: TimesmithCachePolicy,
    private val exportedCallsStore: ExportedCallsStore
) : TimesmithRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentOffset = 0
    private val pageSize = 20
    private var isLoadingMore = false
    private var canLoadMore = true

    override suspend fun login(
        email: String,
        password: String
    ): TimesmithUser {
        val response = api.login(
            TimesmithLoginRequest(
                email = email,
                password = password
            )
        )
        tokenStore.setAccessToken(response.token)
        return response.user
    }

    override suspend fun getCurrentUser(): TimesmithUser {
        return api.getMe().user
    }

    override suspend fun refreshToken(): String {
        val token = api.getFreshToken().token
        tokenStore.setAccessToken(token)
        return token
    }

    override fun isLoggedIn(): Boolean {
        return !tokenStore.getAccessToken().isNullOrBlank()
    }

    override fun logout() {
        tokenStore.clear()

        scope.launch {
            clearAllLocalCache()
        }
    }

    override fun observeProjects(): Flow<List<TimesmithProject>> {
        return metadataDao.observeProjects()
            .map { items -> items.map { it.toDomain() } }
    }

    override fun observeTags(): Flow<List<TimesmithTag>> {
        return metadataDao.observeTags()
            .map { items -> items.map { it.toDomain() } }
    }

    override fun observeTrackedTimeEntries(): Flow<List<TimesmithTimeEntry>> {
        return timeEntryDao.observeAllEntriesWithTags()
            .map { items -> items.map { it.toDomain() } }
    }

    override fun observeTrackedTimeEntry(id: String): Flow<TimesmithTimeEntry?> {
        return timeEntryDao.observeEntryByIdWithTags(id)
            .map { item -> item?.toDomain() }
    }

    override suspend fun refreshProjects(force: Boolean) {
        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_PROJECTS)

        if (!force && cachePolicy.isValid(TimesmithCachePolicy.Companion.CACHE_KEY_PROJECTS, lastUpdated, now)) {
            return
        }

        val remote = api.getProjects()

        metadataDao.clearProjects()
        metadataDao.upsertProjects(
            remote.map { it.toEntity(workspaceId = null, nowEpochMillis = now) }
        )

        updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_PROJECTS)
    }

    override suspend fun refreshTags(force: Boolean) {
        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_TAGS)

        if (!force && cachePolicy.isValid(TimesmithCachePolicy.Companion.CACHE_KEY_TAGS, lastUpdated, now)) {
            return
        }

        val remote = api.getTags()

        metadataDao.clearTags()
        metadataDao.upsertTags(
            remote.map { it.toEntity(workspaceId = null, nowEpochMillis = now) }
        )

        updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_TAGS)
    }

    override suspend fun refreshTrackedTimeEntries(force: Boolean) {
        refreshTags(force = false)

        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES)

        if (!force && cachePolicy.isValid(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES, lastUpdated, now)) {
            return
        }

        currentOffset = 0
        canLoadMore = true

        val syncTagId = resolveSyncTagId()
        if (syncTagId == null) {
            clearTrackedEntriesCache()
            return
        }

        val allEntries = mutableListOf<TimesmithTimeEntry>()
        var offset = 0

        while (true) {
            val response = api.getTimeEntries(
                limit = pageSize,
                offset = offset,
                tagId = syncTagId
            )

            val pageEntries = response.entries
            if (pageEntries.isEmpty()) {
                break
            }

            allEntries += pageEntries
            offset += pageEntries.size

            if (pageEntries.size < pageSize || offset >= response.total) {
                break
            }
        }

        timeEntryDao.clearEntryTagRefs()
        timeEntryDao.clearEntries()
        insertEntries(allEntries)

        currentOffset = allEntries.size
        canLoadMore = false

        updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES)
    }

    override suspend fun loadMoreTrackedTimeEntries() {
        if (isLoadingMore || !canLoadMore) return

        refreshTags(force = false)

        isLoadingMore = true
        try {
            val syncTagId = resolveSyncTagId() ?: run {
                clearTrackedEntriesCache()
                return
            }

            val response = api.getTimeEntries(
                limit = pageSize,
                offset = currentOffset,
                tagId = syncTagId
            )

            val entries = response.entries
            insertEntries(entries)

            currentOffset += entries.size
            canLoadMore = entries.size >= pageSize
        } finally {
            isLoadingMore = false
        }
    }

    override fun canLoadMoreTrackedTimeEntries(): Boolean {
        return canLoadMore
    }

    override suspend fun getCachedProjects(): List<TimesmithProject> {
        return metadataDao.observeProjects()
            .first()
            .map { it.toDomain() }
    }

    override suspend fun getCachedTags(): List<TimesmithTag> {
        return metadataDao.observeTags()
            .first()
            .map { it.toDomain() }
    }

    override suspend fun getCachedTrackedTimeEntry(id: String): TimesmithTimeEntry? {
        return timeEntryDao.getEntryByIdWithTags(id)?.toDomain()
    }

    override suspend fun getProjects(): List<TimesmithProject> {
        refreshProjects(force = false)
        return getCachedProjects()
    }

    override suspend fun getTags(): List<TimesmithTag> {
        refreshTags(force = false)
        return getCachedTags()
    }

    override suspend fun createTag(
        name: String,
        color: String?
    ): TimesmithTag {
        val tag = api.createTag(
            CreateTimesmithTagRequest(
                name = name,
                color = color
            )
        )

        Log.d(TAG, "createTag response: id=${tag.id}, name=${tag.name}, color=${tag.color}")

        val now = System.currentTimeMillis()
        metadataDao.upsertTags(
            listOf(tag.toEntity(workspaceId = null, nowEpochMillis = now))
        )
        updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_TAGS)

        return tag
    }

    override suspend fun getTimeEntries(
        limit: Int,
        offset: Int,
        from: String?,
        to: String?,
        projectId: String?,
        tagId: String?
    ): TimesmithTimeEntriesResponse {
        return api.getTimeEntries(
            limit = limit,
            offset = offset,
            from = from,
            to = to,
            projectId = projectId,
            tagId = tagId
        )
    }

    override suspend fun createTimeEntry(
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "createTimeEntry request: description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}, startTime=${request.startTime}, endTime=${request.endTime}"
        )
        val entry = api.createTimeEntry(request)
        logEntry("createTimeEntry response", entry)
        syncSingleTrackedEntry(entry)
        return entry
    }

    override suspend fun getTimeEntry(
        id: String
    ): TimesmithTimeEntry {
        val entry = api.getTimeEntry(id)
        logEntry("getTimeEntry", entry)
        syncSingleTrackedEntry(entry)
        return entry
    }

    override suspend fun getCurrentTimer(): TimesmithTimeEntry? {
        return try {
            val response = api.getCurrentTimeEntry()

            when {
                response.code() == 204 -> {
                    Log.d(TAG, "getCurrentTimer: 204 No Content")
                    null
                }

                response.isSuccessful -> {
                    val body = response.body()
                    if (body == null) {
                        Log.d(TAG, "getCurrentTimer: successful response with empty body")
                    } else {
                        logEntry("getCurrentTimer", body)
                    }
                    body
                }

                response.code() == 404 -> {
                    Log.d(TAG, "getCurrentTimer: 404 Not Found")
                    null
                }

                else -> {
                    throw HttpException(response)
                }
            }
        } catch (e: HttpException) {
            if (e.code() == 404) {
                Log.d(TAG, "getCurrentTimer: 404 Not Found")
                null
            } else {
                throw e
            }
        }
    }

    override suspend fun startTimer(
        request: StartTimesmithTimerRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "startTimer request: description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}"
        )
        val entry = api.startTimer(request)
        logEntry("startTimer response", entry)
        syncSingleTrackedEntry(entry)
        return entry
    }

    override suspend fun stopCurrentTimer(): TimesmithTimeEntry? {
        return try {
            val stopped = api.stopTimer()
            logEntry("stopCurrentTimer", stopped)
            syncSingleTrackedEntry(stopped)
            stopped
        } catch (e: HttpException) {
            if (e.code() == 404) {
                Log.d(TAG, "stopCurrentTimer: 404 Not Found")
                null
            } else {
                throw e
            }
        }
    }

    override suspend fun updateTimeEntry(
        id: String,
        request: UpdateTimesmithTimeEntryRequest
    ): TimesmithTimeEntry {
        Log.d(
            TAG,
            "updateTimeEntry request: id=$id, description=${request.description}, projectId=${request.projectId}, tagIds=${request.tagIds}, billable=${request.billable}, startTime=${request.startTime}, endTime=${request.endTime}"
        )
        val entry = api.updateTimeEntry(id, request)
        logEntry("updateTimeEntry response", entry)
        syncSingleTrackedEntry(entry)
        return entry
    }

    override suspend fun deleteTimeEntry(id: String) {
        Log.d(TAG, "deleteTimeEntry request: id=$id")
        val response = api.deleteTimeEntry(id)
        if (!response.isSuccessful) {
            throw HttpException(response)
        }

        timeEntryDao.deleteTagRefsForEntries(listOf(id))
        timeEntryDao.deleteEntriesByIds(listOf(id))
        exportedCallsStore.unmarkExportedByTimeEntryIds(listOf(id))
        currentOffset = timeEntryDao.getEntryCount()
        updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES)
    }

    private suspend fun syncSingleTrackedEntry(entry: TimesmithTimeEntry) {
        refreshTags(force = false)

        val syncTagId = resolveSyncTagId()
        if (syncTagId == null) {
            return
        }

        if (entry.safeTagIds.contains(syncTagId)) {
            insertEntries(listOf(entry))
            updateCacheTimestamp(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES)
        } else {
            timeEntryDao.deleteTagRefsForEntries(listOf(entry.id))
            timeEntryDao.deleteEntriesByIds(listOf(entry.id))
            exportedCallsStore.unmarkExportedByTimeEntryIds(listOf(entry.id))
        }

        currentOffset = timeEntryDao.getEntryCount()
    }

    private suspend fun insertEntries(entries: List<TimesmithTimeEntry>) {
        val now = System.currentTimeMillis()
        val entryIds = entries.map { it.id }

        timeEntryDao.upsertEntries(
            entries.map { it.toEntity(now) }
        )

        if (entryIds.isNotEmpty()) {
            timeEntryDao.deleteTagRefsForEntries(entryIds)
        }

        val crossRefs = entries.flatMap { entry ->
            entry.safeTagIds.map { tagId ->
                TimesmithTimeEntryTagCrossRefEntity(
                    timeEntryId = entry.id,
                    tagId = tagId
                )
            }
        }

        if (crossRefs.isNotEmpty()) {
            timeEntryDao.upsertEntryTagCrossRefs(crossRefs)
        }
    }

    private suspend fun resolveSyncTagId(): String? {
        val tags = metadataDao.observeTags().first()
        return tags.firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }?.id
    }

    private suspend fun clearTrackedEntriesCache() {
        currentOffset = 0
        canLoadMore = false
        timeEntryDao.clearEntryTagRefs()
        timeEntryDao.clearEntries()
        metadataDao.deleteCacheMetadata(TimesmithCachePolicy.Companion.CACHE_KEY_ENTRIES)
    }

    private suspend fun clearAllLocalCache() {
        currentOffset = 0
        canLoadMore = true
        isLoadingMore = false

        timeEntryDao.clearEntryTagRefs()
        timeEntryDao.clearEntries()
        metadataDao.clearProjects()
        metadataDao.clearTags()
        metadataDao.clearWorkspaces()
        metadataDao.clearCacheMetadata()
        exportedCallsStore.syncRecentMappings(
            currentMappings = emptyMap(),
            recentCallLogIds = exportedCallsStore.getExportedCallLogIds()
        )
    }

    private suspend fun getCacheTimestamp(key: String): Long? {
        return metadataDao.getCacheMetadata(key)?.updatedAtEpochMillis
    }

    private suspend fun updateCacheTimestamp(key: String) {
        metadataDao.upsertCacheMetadata(
            TimesmithCacheMetadataEntity(
                key = key,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        )
    }

    private fun logEntry(prefix: String, entry: TimesmithTimeEntry) {
        Log.d(
            TAG,
            "$prefix: id=${entry.id}, description=${entry.description}, projectId=${entry.projectId}, rawTagIds=${entry.tagIds}, safeTagIds=${entry.safeTagIds}, billable=${entry.billable}, startTime=${entry.startTime}, endTime=${entry.endTime}, duration=${entry.duration}"
        )
    }

    private companion object {
        private const val TAG = "TimesmithRepository"
        private const val CALL_TRACKER_SYNC_TAG_NAME = "CallTracker"
    }
}