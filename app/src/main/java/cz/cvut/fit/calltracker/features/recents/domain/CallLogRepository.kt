package cz.cvut.fit.calltracker.features.recents.domain

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

interface CallLogRepository {
    suspend fun getRecentCallsPage(
        offset: Int,
        limit: Int,
        forceRefresh: Boolean = false
    ): List<CallLogEntry>

    suspend fun deleteRecentCall(callLogId: String): Boolean
}