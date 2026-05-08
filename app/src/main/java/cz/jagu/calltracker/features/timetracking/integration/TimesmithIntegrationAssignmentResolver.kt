package cz.jagu.calltracker.features.timetracking.integration

import android.util.Log
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationInstance
import cz.jagu.calltracker.core.timesmith.model.TimesmithRemoteActivity
import cz.jagu.calltracker.core.timesmith.model.TimesmithRemoteProject
import cz.jagu.calltracker.features.timetracking.model.TimeEntryIntegrationAssignment
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class TimesmithIntegrationAssignmentResolver @Inject constructor(
    private val timesmithRepository: TimesmithRepository
) {

    private val metadataMutex = Mutex()
    private val projectMetadataCache = mutableMapOf<String, CachedRemoteMetadata<List<TimesmithRemoteProject>>>()
    private val activityMetadataCache = mutableMapOf<String, CachedRemoteMetadata<List<TimesmithRemoteActivity>>>()

    suspend fun resolveForAssignment(
        projectId: String?,
        tagIds: List<String>,
        explicitAssignments: List<TimeEntryIntegrationAssignment>,
        refreshIntegrations: Boolean = false,
        enrichRemoteMetadata: Boolean = true
    ): List<TimeEntryIntegrationAssignment> {
        val cleanedExplicit = IntegrationAssignmentMerger.collapseCurrentBatch(
            explicitAssignments
        )

        val resolvedFromMappings = resolveFromTimesmithIntegrationMappings(
            projectId = projectId,
            tagIds = tagIds,
            refreshIntegrations = refreshIntegrations,
            enrichRemoteMetadata = enrichRemoteMetadata
        )

        if (cleanedExplicit.isEmpty()) {
            return resolvedFromMappings
        }

        /*
         * The current Timesmith project/tag mapping must be able to replace an old
         * explicit issue assignment.
         *
         * This fixes the Redmine case:
         * - old saved state: concrete Redmine issue
         * - user changes the entry back to project-level link
         * - next call must use the project link, not the old issue
         *
         * So for the same integration instance:
         * - if a current mapped project exists, it wins over stale explicit issue
         * - if no mapped project exists, a fresh explicit issue can still be used
         */
        val merged = mergeExplicitWithCurrentMappings(
            explicitAssignments = cleanedExplicit,
            mappedAssignments = resolvedFromMappings
        )

        val enrichedMerged = if (enrichRemoteMetadata) {
            enrichAssignments(merged)
        } else {
            merged
        }

        return IntegrationAssignmentMerger.collapseCurrentBatch(enrichedMerged)
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
    }

    private fun mergeExplicitWithCurrentMappings(
        explicitAssignments: List<TimeEntryIntegrationAssignment>,
        mappedAssignments: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        val keys = (explicitAssignments + mappedAssignments)
            .map { it.instanceId to it.integrationId }
            .distinct()

        return keys.mapNotNull { key ->
            val explicitForKey = explicitAssignments.filter {
                it.instanceId == key.first && it.integrationId == key.second
            }

            val mappedForKey = mappedAssignments.filter {
                it.instanceId == key.first && it.integrationId == key.second
            }

            val mappedProject = mappedForKey.firstOrNull { it.hasProjectTarget }
            val mappedActivity = mappedForKey.firstOrNull { it.hasActivityTarget }
            val explicitIssue = explicitForKey.firstOrNull { it.hasIssueTarget }
            val explicitProject = explicitForKey.firstOrNull { it.hasProjectTarget }
            val explicitActivity = explicitForKey.firstOrNull { it.hasActivityTarget }

            when {
                mappedProject != null -> {
                    IntegrationAssignmentMerger.mergeMetadata(
                        primary = mappedProject.copy(
                            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
                        ),
                        fallbacks = listOfNotNull(
                            mappedActivity,
                            explicitProject,
                            explicitActivity,
                            explicitIssue
                        )
                    )
                }

                explicitProject != null -> {
                    IntegrationAssignmentMerger.mergeMetadata(
                        primary = explicitProject.copy(
                            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
                        ),
                        fallbacks = listOfNotNull(
                            mappedActivity,
                            explicitActivity,
                            explicitIssue
                        )
                    )
                }

                explicitIssue != null -> {
                    IntegrationAssignmentMerger.mergeMetadata(
                        primary = explicitIssue.copy(
                            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_ISSUE
                        ),
                        fallbacks = listOfNotNull(
                            mappedActivity,
                            explicitActivity
                        )
                    )
                }

                mappedActivity != null -> {
                    mappedActivity.copy(
                        linkType = mappedActivity.linkType
                            ?: TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY
                    )
                }

                explicitActivity != null -> {
                    explicitActivity.copy(
                        linkType = explicitActivity.linkType
                            ?: TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY
                    )
                }

                else -> null
            }
        }
    }

    private suspend fun resolveFromTimesmithIntegrationMappings(
        projectId: String?,
        tagIds: List<String>,
        refreshIntegrations: Boolean,
        enrichRemoteMetadata: Boolean
    ): List<TimeEntryIntegrationAssignment> {
        val cleanedTagIds = tagIds
            .filter { it.isNotBlank() }
            .distinct()

        if (projectId.isNullOrBlank() && cleanedTagIds.isEmpty()) {
            return emptyList()
        }

        runCatching {
            timesmithRepository.refreshIntegrations(force = refreshIntegrations)
        }.onFailure { throwable ->
            Log.w(
                TAG,
                "Could not refresh integrations before resolving assignment, using cached integrations",
                throwable
            )
        }

        val adapters = timesmithRepository.getCachedIntegrations()
        if (adapters.isEmpty()) {
            return emptyList()
        }

        val resolved = mutableListOf<TimeEntryIntegrationAssignment>()

        adapters.forEach { adapter ->
            adapter.instances
                .filter { it.enabled }
                .forEach { instance ->
                    val projectAssignment = resolveProjectAssignment(
                        adapter = adapter,
                        instance = instance,
                        projectId = projectId,
                        enrichRemoteMetadata = enrichRemoteMetadata
                    )

                    val activityAssignment = resolveBestActivityAssignment(
                        adapter = adapter,
                        instance = instance,
                        tagIds = cleanedTagIds,
                        enrichRemoteMetadata = enrichRemoteMetadata
                    )

                    when {
                        projectAssignment != null -> {
                            resolved += projectAssignment.copy(
                                remoteActivityId = activityAssignment?.remoteActivityId,
                                remoteActivityName = activityAssignment?.remoteActivityName
                            )
                        }

                        activityAssignment != null -> {
                            resolved += activityAssignment
                        }
                    }
                }
        }

        return resolved
            .filter { it.isValid }
            .distinctBy { it.dedupeKey() }
    }

    private suspend fun resolveProjectAssignment(
        adapter: TimesmithIntegrationAdapter,
        instance: TimesmithIntegrationInstance,
        projectId: String?,
        enrichRemoteMetadata: Boolean
    ): TimeEntryIntegrationAssignment? {
        if (projectId.isNullOrBlank()) return null

        val remoteProjectId = instance.projectMappings
            .entries
            .firstOrNull { (_, timesmithProjectId) ->
                timesmithProjectId == projectId
            }
            ?.key
            ?: return null

        val remoteProject = if (enrichRemoteMetadata) {
            getRemoteProjectsCached(instance.instanceId)
                .firstOrNull { project -> project.id == remoteProjectId }
        } else {
            null
        }

        return TimeEntryIntegrationAssignment(
            instanceId = instance.instanceId,
            integrationId = adapter.id,
            remoteProjectId = remoteProjectId,
            remoteProjectKey = remoteProject?.key?.takeIf { it.isNotBlank() } ?: remoteProjectId,
            remoteProjectName = remoteProject?.name,
            remoteProjectUrl = remoteProject?.url,
            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_PROJECT
        )
    }

    private suspend fun resolveBestActivityAssignment(
        adapter: TimesmithIntegrationAdapter,
        instance: TimesmithIntegrationInstance,
        tagIds: List<String>,
        enrichRemoteMetadata: Boolean
    ): TimeEntryIntegrationAssignment? {
        if (tagIds.isEmpty()) return null

        val matchedMapping = instance.tagMappings
            .entries
            .firstOrNull { (key, value) ->
                key in tagIds || value in tagIds
            }
            ?: run {
                Log.d(
                    TAG,
                    "No integration activity mapping matched: " +
                            "instanceId=${instance.instanceId}, " +
                            "integrationId=${adapter.id}, " +
                            "entryTagIds=$tagIds, " +
                            "tagMappings=${instance.tagMappings}"
                )
                return null
            }

        val key = matchedMapping.key
        val value = matchedMapping.value

        val remoteActivityId = when {
            value in tagIds -> key
            key in tagIds -> value
            else -> null
        } ?: return null

        val timesmithTagId = when {
            value in tagIds -> value
            key in tagIds -> key
            else -> null
        }

        val remoteActivities = if (enrichRemoteMetadata) {
            getRemoteActivitiesCached(instance.instanceId)
        } else {
            emptyList()
        }

        val remoteActivity = remoteActivities.firstOrNull { activity ->
            activity.id == remoteActivityId
        }

        Log.d(
            TAG,
            "Resolved integration activity mapping: " +
                    "instanceId=${instance.instanceId}, " +
                    "integrationId=${adapter.id}, " +
                    "remoteActivityId=$remoteActivityId, " +
                    "remoteActivityName=${remoteActivity?.name}, " +
                    "timesmithTagId=$timesmithTagId, " +
                    "rawMappingKey=$key, " +
                    "rawMappingValue=$value"
        )

        return TimeEntryIntegrationAssignment(
            instanceId = instance.instanceId,
            integrationId = adapter.id,
            remoteActivityId = remoteActivityId,
            remoteActivityName = remoteActivity?.name,
            linkType = TimeEntryIntegrationAssignment.LINK_TYPE_ACTIVITY
        )
    }

    private suspend fun enrichAssignments(
        assignments: List<TimeEntryIntegrationAssignment>
    ): List<TimeEntryIntegrationAssignment> {
        return assignments.map { assignment ->
            val remoteProject = assignment.remoteProjectId
                ?.takeIf { it.isNotBlank() }
                ?.let { remoteProjectId ->
                    getRemoteProjectsCached(assignment.instanceId)
                        .firstOrNull { project -> project.id == remoteProjectId }
                }

            val remoteActivity = assignment.remoteActivityId
                ?.takeIf { it.isNotBlank() }
                ?.let { activityId ->
                    getRemoteActivitiesCached(assignment.instanceId)
                        .firstOrNull { activity -> activity.id == activityId }
                }

            assignment.copy(
                remoteProjectKey = assignment.remoteProjectKey
                    ?: remoteProject?.key
                    ?: assignment.remoteProjectId,
                remoteProjectName = assignment.remoteProjectName
                    ?: remoteProject?.name,
                remoteProjectUrl = assignment.remoteProjectUrl
                    ?: remoteProject?.url,
                remoteActivityName = assignment.remoteActivityName
                    ?: remoteActivity?.name
            )
        }.filter { it.isValid }.distinctBy { it.dedupeKey() }
    }

    private suspend fun getRemoteProjectsCached(
        instanceId: String
    ): List<TimesmithRemoteProject> {
        if (instanceId.isBlank()) return emptyList()

        val now = System.currentTimeMillis()

        val cachedProjects = metadataMutex.withLock {
            val cached = projectMetadataCache[instanceId]
            if (cached != null && now - cached.cachedAtMillis < REMOTE_METADATA_TTL_MILLIS) {
                cached.value
            } else {
                null
            }
        }

        if (cachedProjects != null) return cachedProjects

        val fresh = runCatching {
            timesmithRepository.getIntegrationProjects(instanceId)
        }.onFailure { throwable ->
            Log.w(TAG, "Could not load remote projects for instanceId=$instanceId", throwable)
        }.getOrDefault(emptyList())

        metadataMutex.withLock {
            projectMetadataCache[instanceId] = CachedRemoteMetadata(
                value = fresh,
                cachedAtMillis = System.currentTimeMillis()
            )
        }

        return fresh
    }

    private suspend fun getRemoteActivitiesCached(
        instanceId: String
    ): List<TimesmithRemoteActivity> {
        if (instanceId.isBlank()) return emptyList()

        val now = System.currentTimeMillis()

        val cachedActivities = metadataMutex.withLock {
            val cached = activityMetadataCache[instanceId]
            if (cached != null && now - cached.cachedAtMillis < REMOTE_METADATA_TTL_MILLIS) {
                cached.value
            } else {
                null
            }
        }

        if (cachedActivities != null) return cachedActivities

        val fresh = runCatching {
            timesmithRepository.getIntegrationActivities(instanceId)
        }.onFailure { throwable ->
            Log.w(TAG, "Could not load remote activities for instanceId=$instanceId", throwable)
        }.getOrDefault(emptyList())

        metadataMutex.withLock {
            activityMetadataCache[instanceId] = CachedRemoteMetadata(
                value = fresh,
                cachedAtMillis = System.currentTimeMillis()
            )
        }

        return fresh
    }

    private data class CachedRemoteMetadata<T>(
        val value: T,
        val cachedAtMillis: Long
    )

    private companion object {
        private const val TAG = "IntegrationResolver"
        private const val REMOTE_METADATA_TTL_MILLIS = 15 * 60 * 1000L
    }
}