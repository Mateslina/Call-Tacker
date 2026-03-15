package cz.cvut.fit.calltracker.features.recents.data

import cz.cvut.fit.calltracker.features.recents.data.source.AndroidCallLogDataSource
import cz.cvut.fit.calltracker.features.recents.domain.CallLogRepository
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class CallLogRepositoryImpl @Inject constructor(
    private val ds: AndroidCallLogDataSource
) : CallLogRepository {

    private val cacheMutex = Mutex()

    private var cachedItems: List<CallLogEntry> = emptyList()
    private var cachedLimit: Int = 0
    private var cachedAtMillis: Long = 0L

    private val cacheTtlMillis = 15_000L

    override suspend fun getRecentCalls(limit: Int): List<CallLogEntry> {
        val now = System.currentTimeMillis()

        cacheMutex.withLock {
            val cacheIsFresh =
                cachedItems.isNotEmpty() &&
                        cachedLimit >= limit &&
                        (now - cachedAtMillis) <= cacheTtlMillis

            if (cacheIsFresh) {
                return cachedItems.take(limit)
            }
        }

        val fresh = ds.loadLastCalls(limit)

        cacheMutex.withLock {
            cachedItems = fresh
            cachedLimit = limit
            cachedAtMillis = System.currentTimeMillis()
        }

        return fresh
    }

    override suspend fun deleteRecentCall(callLogId: String): Boolean {
        val deleted = ds.deleteCallById(callLogId)

        if (deleted) {
            cacheMutex.withLock {
                cachedItems = cachedItems.filterNot { it.id == callLogId }
                cachedLimit = cachedItems.size
                cachedAtMillis = System.currentTimeMillis()
            }
        }

        return deleted
    }
}