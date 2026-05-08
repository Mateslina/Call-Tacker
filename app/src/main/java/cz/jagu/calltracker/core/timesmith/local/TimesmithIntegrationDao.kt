package cz.jagu.calltracker.core.timesmith.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class TimesmithIntegrationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertAdapters(
        items: List<TimesmithIntegrationAdapterEntity>
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertInstances(
        items: List<TimesmithIntegrationInstanceEntity>
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertProjectMappings(
        items: List<TimesmithIntegrationProjectMappingEntity>
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun upsertTagMappings(
        items: List<TimesmithIntegrationTagMappingEntity>
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTimeEntryLink(
        item: TimesmithTimeEntryLinkEntity
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTimeEntryLinks(
        items: List<TimesmithTimeEntryLinkEntity>
    )

    @Query("SELECT * FROM timesmith_integration_adapters ORDER BY name COLLATE NOCASE ASC")
    protected abstract suspend fun getAdapters(): List<TimesmithIntegrationAdapterEntity>

    @Query("SELECT * FROM timesmith_integration_instances ORDER BY name COLLATE NOCASE ASC")
    protected abstract suspend fun getInstances(): List<TimesmithIntegrationInstanceEntity>

    @Query("SELECT * FROM timesmith_integration_project_mappings")
    abstract suspend fun getProjectMappings(): List<TimesmithIntegrationProjectMappingEntity>

    @Query("SELECT * FROM timesmith_integration_tag_mappings")
    abstract suspend fun getTagMappings(): List<TimesmithIntegrationTagMappingEntity>

    @Query(
        """
        SELECT * FROM timesmith_integration_project_mappings
        WHERE timesmithProjectId = :timesmithProjectId
        """
    )
    abstract suspend fun getProjectMappingsForTimesmithProject(
        timesmithProjectId: String
    ): List<TimesmithIntegrationProjectMappingEntity>

    @Query(
        """
        SELECT * FROM timesmith_integration_tag_mappings
        WHERE timesmithTagId IN (:timesmithTagIds)
        """
    )
    abstract suspend fun getTagMappingsForTimesmithTags(
        timesmithTagIds: List<String>
    ): List<TimesmithIntegrationTagMappingEntity>

    @Query(
        """
        SELECT * FROM timesmith_time_entry_links
        WHERE timeEntryId = :timeEntryId
        """
    )
    abstract suspend fun getTimeEntryLinksForEntry(
        timeEntryId: String
    ): List<TimesmithTimeEntryLinkEntity>

    @Query(
        """
        DELETE FROM timesmith_time_entry_links
        WHERE timeEntryId = :timeEntryId AND instanceId = :instanceId
        """
    )
    abstract suspend fun deleteTimeEntryLink(
        timeEntryId: String,
        instanceId: String
    )

    @Query(
        """
        DELETE FROM timesmith_time_entry_links
        WHERE timeEntryId IN (:timeEntryIds)
        """
    )
    abstract suspend fun deleteTimeEntryLinksForEntries(
        timeEntryIds: List<String>
    )

    @Query("DELETE FROM timesmith_integration_adapters")
    protected abstract suspend fun clearAdapters()

    @Query("DELETE FROM timesmith_integration_instances")
    protected abstract suspend fun clearInstances()

    @Query("DELETE FROM timesmith_integration_project_mappings")
    protected abstract suspend fun clearProjectMappings()

    @Query("DELETE FROM timesmith_integration_tag_mappings")
    protected abstract suspend fun clearTagMappings()

    @Query("DELETE FROM timesmith_time_entry_links")
    abstract suspend fun clearTimeEntryLinks()

    @Transaction
    open suspend fun replaceIntegrations(
        adapters: List<TimesmithIntegrationAdapterEntity>,
        instances: List<TimesmithIntegrationInstanceEntity>,
        projectMappings: List<TimesmithIntegrationProjectMappingEntity>,
        tagMappings: List<TimesmithIntegrationTagMappingEntity>
    ) {
        clearProjectMappings()
        clearTagMappings()
        clearInstances()
        clearAdapters()

        if (adapters.isNotEmpty()) {
            upsertAdapters(adapters)
        }

        if (instances.isNotEmpty()) {
            upsertInstances(instances)
        }

        if (projectMappings.isNotEmpty()) {
            upsertProjectMappings(projectMappings)
        }

        if (tagMappings.isNotEmpty()) {
            upsertTagMappings(tagMappings)
        }
    }

    @Transaction
    open suspend fun getSnapshot(): TimesmithIntegrationCacheSnapshot {
        return TimesmithIntegrationCacheSnapshot(
            adapters = getAdapters(),
            instances = getInstances(),
            projectMappings = getProjectMappings(),
            tagMappings = getTagMappings()
        )
    }

    @Transaction
    open suspend fun clearIntegrations() {
        clearProjectMappings()
        clearTagMappings()
        clearInstances()
        clearAdapters()
    }

    @Transaction
    open suspend fun clearAllIntegrationCache() {
        clearIntegrations()
        clearTimeEntryLinks()
    }
}