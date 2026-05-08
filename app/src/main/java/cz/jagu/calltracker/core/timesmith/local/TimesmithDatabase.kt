package cz.jagu.calltracker.core.timesmith.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TimesmithProjectEntity::class,
        TimesmithTagEntity::class,
        TimesmithWorkspaceEntity::class,
        TimesmithTimeEntryEntity::class,
        TimesmithTimeEntryTagCrossRefEntity::class,
        TimesmithCacheMetadataEntity::class,
        PendingTimesmithExportEntity::class,
        TimesmithIntegrationAdapterEntity::class,
        TimesmithIntegrationInstanceEntity::class,
        TimesmithIntegrationProjectMappingEntity::class,
        TimesmithIntegrationTagMappingEntity::class,
        TimesmithTimeEntryLinkEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(TimesmithTypeConverters::class)
abstract class TimesmithDatabase : RoomDatabase() {
    abstract fun metadataDao(): TimesmithMetadataDao
    abstract fun timeEntryDao(): TimesmithTimeEntryDao
    abstract fun pendingExportDao(): PendingTimesmithExportDao
    abstract fun integrationDao(): TimesmithIntegrationDao
}