package cz.cvut.fit.calltracker.features.timetracking.calllog

interface CallLogResolver {
    suspend fun resolveLastCall(
        afterMillis: Long
    ): ResolvedCallLogEntry?
}