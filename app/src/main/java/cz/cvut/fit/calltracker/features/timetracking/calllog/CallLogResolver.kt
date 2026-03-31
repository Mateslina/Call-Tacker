package cz.cvut.fit.calltracker.features.timetracking.calllog

interface CallLogResolver {
    suspend fun resolveLastCall(
        afterMillis: Long
    ): ResolvedCallLogEntry?

    suspend fun resolveRecentCalls(
        afterMillis: Long,
        limit: Int = 10
    ): List<ResolvedCallLogEntry>
}
