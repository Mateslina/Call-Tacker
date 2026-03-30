package cz.cvut.fit.calltracker.core.timesmith.domain

import javax.inject.Inject
import javax.inject.Singleton
import cz.cvut.fit.calltracker.core.timesmith.local.TimesmithMetadataDao
import cz.cvut.fit.calltracker.core.timesmith.local.TimesmithTimeEntryDao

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