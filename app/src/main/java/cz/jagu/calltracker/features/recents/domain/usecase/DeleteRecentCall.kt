package cz.jagu.calltracker.features.recents.domain.usecase

import cz.jagu.calltracker.features.recents.domain.CallLogRepository
import javax.inject.Inject

class DeleteRecentCall @Inject constructor(
    private val repository: CallLogRepository
) {
    suspend operator fun invoke(callLogId: String): Boolean =
        repository.deleteRecentCall(callLogId)
}