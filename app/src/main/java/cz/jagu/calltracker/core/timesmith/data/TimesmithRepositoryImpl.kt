package cz.jagu.calltracker.core.timesmith.data

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.core.timesmith.api.TimesmithApiDescription
import cz.jagu.calltracker.core.timesmith.auth.TimesmithAccessTokenStore
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.local.TimesmithCacheMetadataEntity
import cz.jagu.calltracker.core.timesmith.local.TimesmithCachePolicy
import cz.jagu.calltracker.core.timesmith.local.TimesmithIntegrationDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryTagCrossRefEntity
import cz.jagu.calltracker.core.timesmith.local.toAdapterEntity
import cz.jagu.calltracker.core.timesmith.local.toDomain
import cz.jagu.calltracker.core.timesmith.local.toEntity
import cz.jagu.calltracker.core.timesmith.local.toInstanceEntities
import cz.jagu.calltracker.core.timesmith.local.toProjectMappingEntities
import cz.jagu.calltracker.core.timesmith.local.toTagMappingEntities
import cz.jagu.calltracker.core.timesmith.model.CreateTimesmithTagRequest
import cz.jagu.calltracker.core.timesmith.model.DeleteTimeEntryLinkResponse
import cz.jagu.calltracker.core.timesmith.model.StartTimesmithTimerRequest
import cz.jagu.calltracker.core.timesmith.model.TimeEntryLinkRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithLoginRequest
import cz.jagu.calltracker.core.timesmith.model.TimesmithProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithRemoteActivity
import cz.jagu.calltracker.core.timesmith.model.TimesmithRemoteIssue
import cz.jagu.calltracker.core.timesmith.model.TimesmithRemoteProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithTag
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntriesResponse
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink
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
    private val integrationDao: TimesmithIntegrationDao,
    private val cachePolicy: TimesmithCachePolicy,
    private val exportedCallsStore: ExportedCallsStore,
    private val gson: Gson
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
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_PROJECTS)

        if (
            !force &&
            cachePolicy.isValid(
                key = TimesmithCachePolicy.CACHE_KEY_PROJECTS,
                lastUpdated = lastUpdated,
                now = now
            )
        ) {
            return
        }

        val remote = api.getProjects()

        metadataDao.clearProjects()
        metadataDao.upsertProjects(
            remote.map { project ->
                project.toEntity(
                    workspaceId = null,
                    nowEpochMillis = now
                )
            }
        )

        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_PROJECTS)
    }

    override suspend fun refreshTags(force: Boolean) {
        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_TAGS)

        if (
            !force &&
            cachePolicy.isValid(
                key = TimesmithCachePolicy.CACHE_KEY_TAGS,
                lastUpdated = lastUpdated,
                now = now
            )
        ) {
            return
        }

        val remote = api.getTags()

        metadataDao.clearTags()
        metadataDao.upsertTags(
            remote.map { tag ->
                tag.toEntity(
                    workspaceId = null,
                    nowEpochMillis = now
                )
            }
        )

        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_TAGS)
    }

    override suspend fun refreshTrackedTimeEntries(force: Boolean) {
        refreshTags(force = false)

        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_ENTRIES)

        if (
            !force &&
            cachePolicy.isValid(
                key = TimesmithCachePolicy.CACHE_KEY_ENTRIES,
                lastUpdated = lastUpdated,
                now = now
            )
        ) {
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

        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_ENTRIES)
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
        val entry = timeEntryDao.getEntryByIdWithTags(id)?.toDomain() ?: return null
        val links = integrationDao.getTimeEntryLinksForEntry(id)
            .map { it.toDomain() }

        return entry.copy(cachedLinks = links)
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

        Log.d(
            TAG,
            "createTag response: id=${tag.id}, name=${tag.name}, color=${tag.color}"
        )

        val now = System.currentTimeMillis()

        metadataDao.upsertTags(
            listOf(
                tag.toEntity(
                    workspaceId = null,
                    nowEpochMillis = now
                )
            )
        )

        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_TAGS)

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
            "createTimeEntry request: description=${request.description}, " +
                    "projectId=${request.projectId}, tagIds=${request.tagIds}, " +
                    "billable=${request.billable}, startTime=${request.startTime}, " +
                    "endTime=${request.endTime}"
        )

        val entry = api.createTimeEntry(request)

        logEntry("createTimeEntry response", entry)
        syncSingleTrackedEntry(entry)

        return entry
    }

    override suspend fun getTimeEntry(
        id: String
    ): TimesmithTimeEntry {
        val rawEntry = api.getTimeEntry(id)
        val entry = enrichTimeEntryWithIntegrationLinks(rawEntry)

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
            "startTimer request: description=${request.description}, " +
                    "projectId=${request.projectId}, tagIds=${request.tagIds}, " +
                    "billable=${request.billable}"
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
            "updateTimeEntry request: id=$id, description=${request.description}, " +
                    "projectId=${request.projectId}, tagIds=${request.tagIds}, " +
                    "billable=${request.billable}, startTime=${request.startTime}, " +
                    "endTime=${request.endTime}"
        )

        val entry = api.updateTimeEntry(
            id = id,
            request = request
        )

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
        integrationDao.deleteTimeEntryLinksForEntries(listOf(id))
        exportedCallsStore.unmarkExportedByTimeEntryIds(listOf(id))

        currentOffset = timeEntryDao.getEntryCount()
        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_ENTRIES)
    }

    override suspend fun refreshIntegrations(force: Boolean) {
        val now = System.currentTimeMillis()
        val lastUpdated = getCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_INTEGRATIONS)

        if (
            !force &&
            cachePolicy.isValid(
                key = TimesmithCachePolicy.CACHE_KEY_INTEGRATIONS,
                lastUpdated = lastUpdated,
                now = now
            )
        ) {
            return
        }

        val remote = api.getIntegrations()

        integrationDao.replaceIntegrations(
            adapters = remote.map { adapter ->
                adapter.toAdapterEntity(
                    gson = gson,
                    nowEpochMillis = now
                )
            },
            instances = remote.flatMap { adapter ->
                adapter.toInstanceEntities(
                    gson = gson,
                    nowEpochMillis = now
                )
            },
            projectMappings = remote.flatMap { adapter ->
                adapter.toProjectMappingEntities(
                    nowEpochMillis = now
                )
            },
            tagMappings = remote.flatMap { adapter ->
                adapter.toTagMappingEntities(
                    nowEpochMillis = now
                )
            }
        )

        updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_INTEGRATIONS)

        Log.d(
            TAG,
            "refreshIntegrations: loaded adapters=${remote.size}, " +
                    "instances=${remote.sumOf { it.instances.size }}, " +
                    "projectMappings=${remote.sumOf { adapter -> adapter.instances.sumOf { it.projectMappings.size } }}, " +
                    "tagMappings=${remote.sumOf { adapter -> adapter.instances.sumOf { it.tagMappings.size } }}"
        )
    }

    override suspend fun getIntegrations(): List<TimesmithIntegrationAdapter> {
        refreshIntegrations(force = false)
        return getCachedIntegrations()
    }

    override suspend fun getCachedIntegrations(): List<TimesmithIntegrationAdapter> {
        return integrationDao.getSnapshot().toDomain(gson)
    }

    override suspend fun getIntegrationProjects(
        instanceId: String
    ): List<TimesmithRemoteProject> {
        val raw = api.getIntegrationProjects(instanceId)
        val result = decodeRemoteProjects(raw)

        Log.d(
            TAG,
            "getIntegrationProjects: instanceId=$instanceId, count=${result.size}"
        )

        return result
    }

    override suspend fun getIntegrationActivities(
        instanceId: String
    ): List<TimesmithRemoteActivity> {
        val raw = api.getIntegrationActivities(instanceId)
        val result = decodeRemoteActivities(raw)

        Log.d(
            TAG,
            "getIntegrationActivities: instanceId=$instanceId, count=${result.size}"
        )

        return result
    }

    override suspend fun searchIntegrationIssues(
        instanceId: String,
        query: String?,
        projectId: String?
    ): List<TimesmithRemoteIssue> {
        val raw = api.searchIntegrationIssues(
            instanceId = instanceId,
            query = query,
            projectId = projectId
        )
        val result = decodeRemoteIssues(raw)

        Log.d(
            TAG,
            "searchIntegrationIssues: instanceId=$instanceId, projectId=$projectId, query=$query, count=${result.size}"
        )

        return result
    }

    override suspend fun upsertTimeEntryLink(
        timeEntryId: String,
        instanceId: String,
        request: TimeEntryLinkRequest
    ): TimesmithTimeEntryLink {
        Log.d(
            TAG,
            "upsertTimeEntryLink request: timeEntryId=$timeEntryId, " +
                    "instanceId=$instanceId, linkType=${request.linkType}, " +
                    "externalIssueId=${request.externalIssueId}, " +
                    "externalIssueKey=${request.externalIssueKey}, " +
                    "externalIssueTitle=${request.externalIssueTitle}, " +
                    "externalIssueUrl=${request.externalIssueUrl}, " +
                    "externalProjectName=${request.externalProjectName}, " +
                    "activityId=${request.activityId}"
        )

        val link = api.upsertTimeEntryLink(
            timeEntryId = timeEntryId,
            instanceId = instanceId,
            request = request
        )

        integrationDao.upsertTimeEntryLink(
            link.toEntity(
                nowEpochMillis = System.currentTimeMillis()
            )
        )

        Log.d(
            TAG,
            "upsertTimeEntryLink response: id=${link.id}, " +
                    "timeEntryId=${link.timeEntryId}, instanceId=${link.instanceId}, " +
                    "linkType=${link.linkType}, externalIssueId=${link.externalIssueId}, " +
                    "externalIssueKey=${link.externalIssueKey}, " +
                    "externalIssueTitle=${link.externalIssueTitle}, " +
                    "externalIssueUrl=${link.externalIssueUrl}"
        )

        return link
    }

    override suspend fun deleteTimeEntryLink(
        timeEntryId: String,
        instanceId: String
    ): DeleteTimeEntryLinkResponse {
        val response = api.deleteTimeEntryLink(
            timeEntryId = timeEntryId,
            instanceId = instanceId
        )

        integrationDao.deleteTimeEntryLink(
            timeEntryId = timeEntryId,
            instanceId = instanceId
        )

        return response
    }

    private suspend fun syncSingleTrackedEntry(entry: TimesmithTimeEntry) {
        refreshTags(force = false)

        val syncTagId = resolveSyncTagId()
        if (syncTagId == null) {
            return
        }

        if (entry.safeTagIds.contains(syncTagId)) {
            insertEntries(listOf(entry))
            updateCacheTimestamp(TimesmithCachePolicy.CACHE_KEY_ENTRIES)
        } else {
            timeEntryDao.deleteTagRefsForEntries(listOf(entry.id))
            timeEntryDao.deleteEntriesByIds(listOf(entry.id))
            integrationDao.deleteTimeEntryLinksForEntries(listOf(entry.id))
            exportedCallsStore.unmarkExportedByTimeEntryIds(listOf(entry.id))
        }

        currentOffset = timeEntryDao.getEntryCount()
    }

    private suspend fun insertEntries(entries: List<TimesmithTimeEntry>) {
        val now = System.currentTimeMillis()
        val entryIds = entries.map { it.id }

        timeEntryDao.upsertEntries(
            entries.map { entry ->
                entry.toEntity(now)
            }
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

        val entriesWithExplicitLinksPayload = entries.filter { it.hasExplicitLinksPayload }

        if (entriesWithExplicitLinksPayload.isNotEmpty()) {
            integrationDao.deleteTimeEntryLinksForEntries(
                entriesWithExplicitLinksPayload.map { it.id }
            )
        }

        val links = entries
            .flatMap { entry ->
                entry.links.map { link ->
                    link.toEntity(nowEpochMillis = now)
                }
            }

        if (links.isNotEmpty()) {
            integrationDao.upsertTimeEntryLinks(links)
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
        integrationDao.clearTimeEntryLinks()
        metadataDao.deleteCacheMetadata(TimesmithCachePolicy.CACHE_KEY_ENTRIES)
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

        integrationDao.clearAllIntegrationCache()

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

    private fun decodeRemoteProjects(
        raw: JsonElement
    ): List<TimesmithRemoteProject> {
        val array = extractArray(
            raw = raw,
            candidateKeys = listOf(
                "projects",
                "remoteProjects",
                "data",
                "items",
                "results"
            )
        ) ?: return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimesmithRemoteProject>>() {}.type
            gson.fromJson<List<TimesmithRemoteProject>>(array, type).orEmpty()
        }.getOrElse { throwable ->
            Log.w(TAG, "Failed to decode integration remote projects: raw=$raw", throwable)
            emptyList()
        }
    }

    private fun decodeRemoteActivities(
        raw: JsonElement
    ): List<TimesmithRemoteActivity> {
        val array = extractArray(
            raw = raw,
            candidateKeys = listOf(
                "activities",
                "remoteActivities",
                "time_entry_activities",
                "data",
                "items",
                "results"
            )
        ) ?: return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimesmithRemoteActivity>>() {}.type
            gson.fromJson<List<TimesmithRemoteActivity>>(array, type).orEmpty()
        }.getOrElse { throwable ->
            Log.w(TAG, "Failed to decode integration remote activities: raw=$raw", throwable)
            emptyList()
        }
    }

    private fun decodeRemoteIssues(
        raw: JsonElement
    ): List<TimesmithRemoteIssue> {
        val array = extractArray(
            raw = raw,
            candidateKeys = listOf(
                "issues",
                "remoteIssues",
                "data",
                "items",
                "results"
            )
        ) ?: return emptyList()

        return runCatching {
            val type = object : TypeToken<List<TimesmithRemoteIssue>>() {}.type
            gson.fromJson<List<TimesmithRemoteIssue>>(array, type).orEmpty()
        }.getOrElse { throwable ->
            Log.w(TAG, "Failed to decode integration remote issues: raw=$raw", throwable)
            emptyList()
        }
    }

    private fun extractArray(
        raw: JsonElement,
        candidateKeys: List<String>
    ): JsonArray? {
        if (raw.isJsonNull) {
            Log.w(TAG, "Expected JSON array or object, got null")
            return null
        }

        if (raw.isJsonArray) {
            return raw.asJsonArray
        }

        if (!raw.isJsonObject) {
            Log.w(TAG, "Expected JSON array or object, got raw=$raw")
            return null
        }

        val obj = raw.asJsonObject

        candidateKeys.forEach { key ->
            val value = obj.get(key)
            if (value != null && value.isJsonArray) {
                return value.asJsonArray
            }
        }

        /*
         * Fallback for responses shaped like:
         *
         * {
         *   "114": { "id": "114", "name": "...", ... },
         *   "115": { "id": "115", "name": "...", ... }
         * }
         */
        val objectValues = obj.entrySet()
            .map { it.value }
            .filter { it != null && it.isJsonObject }

        if (objectValues.isNotEmpty()) {
            val fallbackArray = JsonArray()
            objectValues.forEach { fallbackArray.add(it) }
            return fallbackArray
        }

        Log.w(
            TAG,
            "Could not find array in integration response. keys=${obj.keySet()}, raw=$raw"
        )

        return null
    }

    private fun logEntry(
        prefix: String,
        entry: TimesmithTimeEntry
    ) {
        Log.d(
            TAG,
            "$prefix: id=${entry.id}, description=${entry.description}, " +
                    "projectId=${entry.projectId}, rawTagIds=${entry.tagIds}, " +
                    "safeTagIds=${entry.safeTagIds}, billable=${entry.billable}, " +
                    "startTime=${entry.startTime}, endTime=${entry.endTime}, " +
                    "duration=${entry.duration}, " +
                    "hasExplicitLinksPayload=${entry.hasExplicitLinksPayload}, " +
                    "links=${entry.links.joinToString(prefix = "[", postfix = "]") { link ->
                        "${link.linkType}:${link.externalIssueId}:${link.externalIssueKey.orEmpty()}:${link.externalIssueTitle.orEmpty()}"
                    }}"
        )
    }

    private suspend fun enrichTimeEntryWithIntegrationLinks(
        entry: TimesmithTimeEntry
    ): TimesmithTimeEntry {
        val directLinks = entry.links

        val cachedLinks = runCatching {
            integrationDao.getTimeEntryLinksForEntry(entry.id)
                .map { it.toDomain() }
        }.getOrDefault(emptyList())

        val mergedLinks = mergeTimeEntryLinks(
            directLinks + cachedLinks
        )

        return if (mergedLinks.isEmpty()) {
            entry
        } else {
            entry.copy(cachedLinks = mergedLinks)
        }
    }

    private fun mergeTimeEntryLinks(
        links: List<TimesmithTimeEntryLink>
    ): List<TimesmithTimeEntryLink> {
        return links
            .filter {
                it.timeEntryId.isNotBlank() &&
                        it.instanceId.isNotBlank() &&
                        it.linkType.isNotBlank() &&
                        it.externalIssueId.isNotBlank()
            }
            .groupBy { it.timeEntryId to it.instanceId }
            .values
            .mapNotNull { group ->
                group.firstOrNull {
                    it.linkType.equals("issue", ignoreCase = true)
                } ?: group.firstOrNull {
                    it.linkType.equals("project", ignoreCase = true)
                } ?: group.firstOrNull()
            }
    }

    private companion object {
        private const val TAG = "TimesmithRepository"
        private const val CALL_TRACKER_SYNC_TAG_NAME = "CallTracker"
    }
}