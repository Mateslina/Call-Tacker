package cz.jagu.calltracker.core.timesmith.domain

import cz.jagu.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimesmithCacheManager @Inject constructor(
    private val metadataDao: TimesmithMetadataDao,
    private val timeEntryDao: TimesmithTimeEntryDao
) {

    suspend fun clearLocalCache() {
        timeEntryDao.clearEntryTagRefs()
        timeEntryDao.clearEntries()

        metadataDao.clearProjects()
        metadataDao.clearTags()
        metadataDao.clearWorkspaces()
        metadataDao.clearCacheMetadata()
    }
}