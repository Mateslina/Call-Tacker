package cz.jagu.calltracker.core.timesmith.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import cz.jagu.calltracker.core.timesmith.model.TimesmithProject
import cz.jagu.calltracker.core.timesmith.model.TimesmithTag
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryLink
import cz.jagu.calltracker.core.timesmith.model.TimesmithWorkspace
import cz.jagu.calltracker.core.timesmith.model.TimesmithTimeEntryTag

@Entity(
    tableName = "timesmith_projects",
    indices = [
        Index("workspaceId"),
        Index("name")
    ]
)
data class TimesmithProjectEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val color: String?,
    val description: String?,
    val currency: String?,
    val workspaceId: String?,
    val updatedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_tags",
    indices = [
        Index("workspaceId"),
        Index("name")
    ]
)
data class TimesmithTagEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val color: String?,
    val workspaceId: String?,
    val updatedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_workspaces",
    indices = [
        Index("name")
    ]
)
data class TimesmithWorkspaceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val updatedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_time_entries",
    indices = [
        Index("startTime"),
        Index("endTime"),
        Index("projectId"),
        Index("cachedAtEpochMillis")
    ]
)
data class TimesmithTimeEntryEntity(
    @PrimaryKey
    val id: String,
    val description: String?,
    val billable: Boolean,
    val startTime: String,
    val endTime: String?,
    val duration: Long?,
    val projectId: String?,
    val cachedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_time_entry_tags",
    primaryKeys = ["timeEntryId", "tagId"],
    indices = [
        Index("timeEntryId"),
        Index("tagId")
    ]
)
data class TimesmithTimeEntryTagCrossRefEntity(
    val timeEntryId: String,
    val tagId: String
)

@Entity(
    tableName = "timesmith_cache_metadata"
)
data class TimesmithCacheMetadataEntity(
    @PrimaryKey
    val key: String,
    val updatedAtEpochMillis: Long
)

@Entity(
    tableName = "timesmith_pending_exports",
    indices = [
        Index("status"),
        Index("createdAtEpochMillis"),
        Index("callLogId"),
        Index(value = ["dedupeKey"], unique = true)
    ]
)
data class PendingTimesmithExportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dedupeKey: String,
    val callLogId: String,
    val number: String,
    val displayName: String?,
    val description: String,
    val startTime: String,
    val endTime: String,
    val durationSeconds: Long,
    val projectId: String?,
    val tagIdsJson: String,
    val billable: Boolean,
    val integrationAssignmentsJson: String,
    val createdTimeEntryId: String?,
    val createdAtEpochMillis: Long,
    val status: PendingTimesmithExportStatus,
    val retryCount: Int,
    val lastErrorMessage: String?
)

enum class PendingTimesmithExportStatus {
    PENDING,
    PROCESSING,
    PENDING_LINK,
    FAILED
}

fun TimesmithProjectEntity.toDomain(): TimesmithProject {
    return TimesmithProject(
        id = id,
        name = name,
        color = color,
        description = description,
        currency = currency
    )
}

fun TimesmithTagEntity.toDomain(): TimesmithTag {
    return TimesmithTag(
        id = id,
        name = name,
        color = color
    )
}

fun TimesmithWorkspaceEntity.toDomain(): TimesmithWorkspace {
    return TimesmithWorkspace(
        id = id,
        name = name
    )
}

fun TimesmithTimeEntryEntity.toDomain(
    tagIds: List<String>,
    cachedLinks: List<TimesmithTimeEntryLink> = emptyList()
): TimesmithTimeEntry {
    return TimesmithTimeEntry(
        id = id,
        description = description,
        billable = billable,
        startTime = startTime,
        endTime = endTime,
        duration = duration,
        projectId = projectId,
        tagIds = tagIds,
        timeEntryTags = tagIds.map { tagId ->
            TimesmithTimeEntryTag(
                timeEntryId = id,
                tagId = tagId,
                tag = null
            )
        },
        cachedLinks = cachedLinks
    )
}
fun TimesmithProject.toEntity(
    workspaceId: String?,
    nowEpochMillis: Long
): TimesmithProjectEntity {
    return TimesmithProjectEntity(
        id = id,
        name = name,
        color = color,
        description = description,
        currency = currency,
        workspaceId = workspaceId,
        updatedAtEpochMillis = nowEpochMillis
    )
}

fun TimesmithTag.toEntity(
    workspaceId: String?,
    nowEpochMillis: Long
): TimesmithTagEntity {
    return TimesmithTagEntity(
        id = id,
        name = name,
        color = color,
        workspaceId = workspaceId,
        updatedAtEpochMillis = nowEpochMillis
    )
}

fun TimesmithWorkspace.toEntity(
    nowEpochMillis: Long
): TimesmithWorkspaceEntity {
    return TimesmithWorkspaceEntity(
        id = id,
        name = name,
        updatedAtEpochMillis = nowEpochMillis
    )
}

fun TimesmithTimeEntry.toEntity(
    nowEpochMillis: Long
): TimesmithTimeEntryEntity {
    return TimesmithTimeEntryEntity(
        id = id,
        description = description,
        billable = billable,
        startTime = startTime,
        endTime = endTime,
        duration = duration,
        projectId = projectId,
        cachedAtEpochMillis = nowEpochMillis
    )
}