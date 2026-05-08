package cz.jagu.calltracker.core.timesmith.local

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationAdapter
import cz.jagu.calltracker.core.timesmith.model.TimesmithIntegrationInstance
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink

data class TimesmithIntegrationCacheSnapshot(
    val adapters: List<TimesmithIntegrationAdapterEntity>,
    val instances: List<TimesmithIntegrationInstanceEntity>,
    val projectMappings: List<TimesmithIntegrationProjectMappingEntity>,
    val tagMappings: List<TimesmithIntegrationTagMappingEntity>
)

fun TimesmithIntegrationAdapter.toAdapterEntity(
    gson: Gson,
    nowEpochMillis: Long
): TimesmithIntegrationAdapterEntity {
    return TimesmithIntegrationAdapterEntity(
        id = id,
        name = name,
        capabilitiesJson = capabilities?.let(gson::toJson),
        settingsFieldsJson = settingsFields?.let(gson::toJson),
        cachedAtEpochMillis = nowEpochMillis
    )
}

fun TimesmithIntegrationAdapter.toInstanceEntities(
    gson: Gson,
    nowEpochMillis: Long
): List<TimesmithIntegrationInstanceEntity> {
    return instances.map { instance ->
        TimesmithIntegrationInstanceEntity(
            instanceId = instance.instanceId,
            integrationId = id,
            name = instance.name,
            enabled = instance.enabled,
            settingsJson = instance.settings?.let(gson::toJson),
            cachedAtEpochMillis = nowEpochMillis
        )
    }
}

fun TimesmithIntegrationAdapter.toProjectMappingEntities(
    nowEpochMillis: Long
): List<TimesmithIntegrationProjectMappingEntity> {
    return instances.flatMap { instance ->
        instance.projectMappings.mapNotNull { (remoteProjectId, timesmithProjectId) ->
            val remote = remoteProjectId.trim()
            val local = timesmithProjectId.trim()

            if (remote.isBlank() || local.isBlank()) {
                null
            } else {
                TimesmithIntegrationProjectMappingEntity(
                    instanceId = instance.instanceId,
                    integrationId = id,
                    remoteProjectId = remote,
                    timesmithProjectId = local,
                    cachedAtEpochMillis = nowEpochMillis
                )
            }
        }
    }
}

fun TimesmithIntegrationAdapter.toTagMappingEntities(
    nowEpochMillis: Long
): List<TimesmithIntegrationTagMappingEntity> {
    return instances.flatMap { instance ->
        instance.tagMappings.mapNotNull { (remoteActivityId, timesmithTagId) ->
            val remote = remoteActivityId.trim()
            val local = timesmithTagId.trim()

            if (remote.isBlank() || local.isBlank()) {
                null
            } else {
                TimesmithIntegrationTagMappingEntity(
                    instanceId = instance.instanceId,
                    integrationId = id,
                    remoteActivityId = remote,
                    timesmithTagId = local,
                    cachedAtEpochMillis = nowEpochMillis
                )
            }
        }
    }
}

fun TimesmithTimeEntryLink.toEntity(
    nowEpochMillis: Long
): TimesmithTimeEntryLinkEntity {
    return TimesmithTimeEntryLinkEntity(
        timeEntryId = timeEntryId,
        instanceId = instanceId,
        integrationId = integrationId,
        linkId = id,
        linkType = linkType,
        externalIssueId = externalIssueId,
        externalIssueKey = externalIssueKey,
        externalIssueTitle = externalIssueTitle,
        externalIssueUrl = externalIssueUrl,
        externalProjectName = externalProjectName,
        activityId = activityId,
        cachedAtEpochMillis = nowEpochMillis
    )
}

fun TimesmithTimeEntryLinkEntity.toDomain(): TimesmithTimeEntryLink {
    return TimesmithTimeEntryLink(
        id = linkId ?: "",
        timeEntryId = timeEntryId,
        instanceId = instanceId,
        integrationId = integrationId,
        linkType = linkType,
        externalIssueId = externalIssueId,
        externalIssueKey = externalIssueKey,
        externalIssueTitle = externalIssueTitle,
        externalIssueUrl = externalIssueUrl,
        externalProjectName = externalProjectName,
        activityId = activityId
    )
}

fun TimesmithIntegrationCacheSnapshot.toDomain(
    gson: Gson
): List<TimesmithIntegrationAdapter> {
    val instancesByIntegrationId = instances.groupBy { it.integrationId }
    val projectMappingsByInstanceId = projectMappings.groupBy { it.instanceId }
    val tagMappingsByInstanceId = tagMappings.groupBy { it.instanceId }

    return adapters.map { adapter ->
        val adapterInstances = instancesByIntegrationId[adapter.id].orEmpty()

        TimesmithIntegrationAdapter(
            id = adapter.id,
            name = adapter.name,
            capabilities = decodeMap(
                gson = gson,
                raw = adapter.capabilitiesJson
            ),
            settingsFields = decodeMapList(
                gson = gson,
                raw = adapter.settingsFieldsJson
            ),
            instances = adapterInstances.map { instance ->
                TimesmithIntegrationInstance(
                    instanceId = instance.instanceId,
                    name = instance.name,
                    enabled = instance.enabled,
                    settings = decodeMap(
                        gson = gson,
                        raw = instance.settingsJson
                    ),
                    projectMappings = projectMappingsByInstanceId[instance.instanceId]
                        .orEmpty()
                        .associate { mapping ->
                            mapping.remoteProjectId to mapping.timesmithProjectId
                        },
                    tagMappings = tagMappingsByInstanceId[instance.instanceId]
                        .orEmpty()
                        .associate { mapping ->
                            mapping.remoteActivityId to mapping.timesmithTagId
                        }
                )
            }
        )
    }
}

private fun decodeMap(
    gson: Gson,
    raw: String?
): Map<String, Any?>? {
    if (raw.isNullOrBlank()) return null

    return runCatching {
        val type = object : TypeToken<Map<String, Any?>>() {}.type
        gson.fromJson<Map<String, Any?>>(raw, type)
    }.getOrNull()
}

private fun decodeMapList(
    gson: Gson,
    raw: String?
): List<Map<String, Any?>>? {
    if (raw.isNullOrBlank()) return null

    return runCatching {
        val type = object : TypeToken<List<Map<String, Any?>>>() {}.type
        gson.fromJson<List<Map<String, Any?>>>(raw, type)
    }.getOrNull()
}