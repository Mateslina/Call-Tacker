package cz.jagu.calltracker.core.timesmith.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "timesmith_integration_adapters",
    indices = [
        Index("name")
    ]
)
data class TimesmithIntegrationAdapterEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val capabilitiesJson: String?,
    val settingsFieldsJson: String?,
    val cachedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_integration_instances",
    indices = [
        Index("integrationId"),
        Index("name"),
        Index("enabled")
    ]
)
data class TimesmithIntegrationInstanceEntity(
    @PrimaryKey
    val instanceId: String,
    val integrationId: String,
    val name: String,
    val enabled: Boolean,
    val settingsJson: String?,
    val cachedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_integration_project_mappings",
    primaryKeys = ["instanceId", "remoteProjectId"],
    indices = [
        Index("instanceId"),
        Index("remoteProjectId"),
        Index("timesmithProjectId")
    ]
)
data class TimesmithIntegrationProjectMappingEntity(
    val instanceId: String,
    val integrationId: String,
    val remoteProjectId: String,
    val timesmithProjectId: String,
    val cachedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_integration_tag_mappings",
    primaryKeys = ["instanceId", "remoteActivityId"],
    indices = [
        Index("instanceId"),
        Index("remoteActivityId"),
        Index("timesmithTagId")
    ]
)
data class TimesmithIntegrationTagMappingEntity(
    val instanceId: String,
    val integrationId: String,
    val remoteActivityId: String,
    val timesmithTagId: String,
    val cachedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_time_entry_links",
    primaryKeys = ["timeEntryId", "instanceId"],
    indices = [
        Index("timeEntryId"),
        Index("instanceId"),
        Index("integrationId"),
        Index("linkType"),
        Index("externalIssueId"),
        Index("externalIssueKey")
    ]
)
data class TimesmithTimeEntryLinkEntity(
    val timeEntryId: String,
    val instanceId: String,
    val integrationId: String?,
    val linkId: String?,
    val linkType: String,
    val externalIssueId: String,
    val externalIssueKey: String?,
    val externalIssueTitle: String?,
    val externalIssueUrl: String?,
    val externalProjectName: String?,
    val activityId: Int?,
    val cachedAtEpochMillis: Long
)