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
    private var cachedAtMillis: Long = 0L

    private val cacheTtlMillis = 15_000L

    override suspend fun getRecentCallsPage(
        offset: Int,
        limit: Int,
        forceRefresh: Boolean
    ): List<CallLogEntry> {
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            cacheMutex.withLock {
                val neededSize = offset + limit
                val cacheIsFresh =
                    cachedItems.isNotEmpty() &&
                            cachedItems.size >= neededSize &&
                            (now - cachedAtMillis) <= cacheTtlMillis

                if (cacheIsFresh) {
                    return cachedItems.drop(offset).take(limit)
                }
            }
        }

        val freshPage = ds.loadCallsPage(offset = offset, limit = limit)

        cacheMutex.withLock {
            if (offset == 0 || forceRefresh) {
                cachedItems = freshPage.distinctBy { it.id }
                cachedAtMillis = System.currentTimeMillis()
                return freshPage
            }

            val prefix = if (offset <= cachedItems.size) {
                cachedItems.take(offset)
            } else {
                cachedItems
            }

            val merged = buildList {
                addAll(prefix)
                addAll(freshPage)
            }.distinctBy { it.id }

            if (merged.size >= cachedItems.size) {
                cachedItems = merged
                cachedAtMillis = System.currentTimeMillis()
            }
        }

        return freshPage
    }

    override suspend fun deleteRecentCall(callLogId: String): Boolean {
        val deleted = ds.deleteCallById(callLogId)

        if (deleted) {
            cacheMutex.withLock {
                cachedItems = cachedItems.filterNot { it.id == callLogId }
                cachedAtMillis = System.currentTimeMillis()
            }
        }

        return deleted
    }
}