package cz.cvut.fit.calltracker.features.recents.domain.usecase

import cz.cvut.fit.calltracker.features.recents.domain.CallLogRepository
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import javax.inject.Inject

class GetRecentCalls @Inject constructor(
    private val repository: CallLogRepository
) {
    suspend operator fun invoke(
        offset: Int,
        limit: Int,
        forceRefresh: Boolean = false
    ): List<CallLogEntry> = repository.getRecentCallsPage(
        offset = offset,
        limit = limit,
        forceRefresh = forceRefresh
    )
}