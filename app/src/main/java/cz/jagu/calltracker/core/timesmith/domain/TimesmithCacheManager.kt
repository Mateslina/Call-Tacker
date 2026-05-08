package cz.jagu.calltracker.core.timesmith.domain

import cz.jagu.calltracker.core.timesmith.local.TimesmithIntegrationDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.jagu.calltracker.core.timesmith.local.TimesmithTimeEntryDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimesmithCacheManager @Inject constructor(
    private val metadataDao: TimesmithMetadataDao,
    private val timeEntryDao: TimesmithTimeEntryDao,
    private val integrationDao: TimesmithIntegrationDao
) {

    suspend fun clearLocalCache() {
        timeEntryDao.clearEntryTagRefs()
        timeEntryDao.clearEntries()

        metadataDao.clearProjects()
        metadataDao.clearTags()
        metadataDao.clearWorkspaces()
        metadataDao.clearCacheMetadata()

        integrationDao.clearAllIntegrationCache()
    }
}