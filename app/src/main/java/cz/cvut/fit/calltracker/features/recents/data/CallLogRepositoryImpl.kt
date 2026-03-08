package cz.cvut.fit.calltracker.features.recents.data

import cz.cvut.fit.calltracker.features.recents.data.source.AndroidCallLogDataSource
import cz.cvut.fit.calltracker.features.recents.domain.CallLogRepository
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import javax.inject.Inject

class CallLogRepositoryImpl @Inject constructor(
    private val ds: AndroidCallLogDataSource
) : CallLogRepository {
    override suspend fun getRecentCalls(limit: Int): List<CallLogEntry> =
        ds.loadLastCalls(limit)
}