package cz.jagu.calltracker.core.timesmith.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TimesmithMetadataDao {

    @Query("SELECT * FROM timesmith_projects ORDER BY name COLLATE NOCASE ASC")
    fun observeProjects(): Flow<List<TimesmithProjectEntity>>

    @Query("SELECT * FROM timesmith_tags ORDER BY name COLLATE NOCASE ASC")
    fun observeTags(): Flow<List<TimesmithTagEntity>>

    @Query("SELECT * FROM timesmith_workspaces ORDER BY name COLLATE NOCASE ASC")
    fun observeWorkspaces(): Flow<List<TimesmithWorkspaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(items: List<TimesmithProjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTags(items: List<TimesmithTagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaces(items: List<TimesmithWorkspaceEntity>)

    @Query("DELETE FROM timesmith_projects")
    suspend fun clearProjects()

    @Query("DELETE FROM timesmith_tags")
    suspend fun clearTags()

    @Query("DELETE FROM timesmith_workspaces")
    suspend fun clearWorkspaces()

    @Query("SELECT * FROM timesmith_cache_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getCacheMetadata(key: String): TimesmithCacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCacheMetadata(item: TimesmithCacheMetadataEntity)

    @Query("DELETE FROM timesmith_cache_metadata WHERE `key` = :key")
    suspend fun deleteCacheMetadata(key: String)

    @Query("DELETE FROM timesmith_cache_metadata")
    suspend fun clearCacheMetadata()
}

@Dao
interface TimesmithTimeEntryDao {

    @Transaction
    @Query(
        """
        SELECT * FROM timesmith_time_entries
        ORDER BY startTime DESC
        """
    )
    fun observeAllEntriesWithTags(): Flow<List<TimesmithTimeEntryWithTagsLocal>>

    @Transaction
    @Query(
        """
        SELECT * FROM timesmith_time_entries
        WHERE id = :id
        LIMIT 1
        """
    )
    fun observeEntryByIdWithTags(id: String): Flow<TimesmithTimeEntryWithTagsLocal?>

    @Transaction
    @Query(
        """
        SELECT * FROM timesmith_time_entries
        WHERE id = :id
        LIMIT 1
        """
    )
    suspend fun getEntryByIdWithTags(id: String): TimesmithTimeEntryWithTagsLocal?

    @Transaction
    @Query(
        """
        SELECT * FROM timesmith_time_entries
        ORDER BY startTime DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getEntriesPageWithTags(
        limit: Int,
        offset: Int
    ): List<TimesmithTimeEntryWithTagsLocal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(items: List<TimesmithTimeEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntryTagCrossRefs(items: List<TimesmithTimeEntryTagCrossRefEntity>)

    @Query("DELETE FROM timesmith_time_entry_tags WHERE timeEntryId IN (:entryIds)")
    suspend fun deleteTagRefsForEntries(entryIds: List<String>)

    @Query("DELETE FROM timesmith_time_entries WHERE id IN (:entryIds)")
    suspend fun deleteEntriesByIds(entryIds: List<String>)

    @Query("DELETE FROM timesmith_time_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM timesmith_time_entry_tags")
    suspend fun clearEntryTagRefs()

    @Query("SELECT COUNT(*) FROM timesmith_time_entries")
    suspend fun getEntryCount(): Int
}

@Dao
interface PendingTimesmithExportDao {

    @Query(
        """
        SELECT * FROM timesmith_pending_exports
        WHERE status IN ('PENDING', 'PENDING_LINK', 'FAILED')
        ORDER BY createdAtEpochMillis ASC
        """
    )
    suspend fun getPendingOrFailed(): List<PendingTimesmithExportEntity>

    @Query(
        """
        SELECT * FROM timesmith_pending_exports
        WHERE dedupeKey = :dedupeKey
        LIMIT 1
        """
    )
    suspend fun getByDedupeKey(dedupeKey: String): PendingTimesmithExportEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: PendingTimesmithExportEntity): Long

    @Query(
        """
        UPDATE timesmith_pending_exports
        SET status = :status,
            retryCount = :retryCount,
            lastErrorMessage = :lastErrorMessage
        WHERE id = :id
        """
    )
    suspend fun updateState(
        id: Long,
        status: PendingTimesmithExportStatus,
        retryCount: Int,
        lastErrorMessage: String?
    )

    @Query(
        """
        UPDATE timesmith_pending_exports
        SET status = :status,
            createdTimeEntryId = :createdTimeEntryId,
            integrationAssignmentsJson = :integrationAssignmentsJson,
            retryCount = :retryCount,
            lastErrorMessage = :lastErrorMessage
        WHERE id = :id
        """
    )
    suspend fun updateLinkPendingState(
        id: Long,
        status: PendingTimesmithExportStatus,
        createdTimeEntryId: String,
        integrationAssignmentsJson: String,
        retryCount: Int,
        lastErrorMessage: String?
    )

    @Query("DELETE FROM timesmith_pending_exports WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM timesmith_pending_exports")
    fun observePendingCount(): Flow<Int>
}