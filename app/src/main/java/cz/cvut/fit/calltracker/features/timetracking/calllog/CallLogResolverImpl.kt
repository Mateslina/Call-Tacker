package cz.cvut.fit.calltracker.features.timetracking.calllog

import android.content.Context
import android.provider.CallLog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class CallLogResolverImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : CallLogResolver {

    override suspend fun resolveLastCall(
        afterMillis: Long
    ): ResolvedCallLogEntry? {
        return resolveRecentCalls(afterMillis = afterMillis, limit = 1).firstOrNull()
    }

    override suspend fun resolveRecentCalls(
        afterMillis: Long,
        limit: Int
    ): List<ResolvedCallLogEntry> = withContext(Dispatchers.IO) {
        val safeLimit = limit.coerceIn(1, 50)

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.CACHED_NAME
        )

        val selection = "${CallLog.Calls.DATE} > ?"
        val selectionArgs = arrayOf(afterMillis.toString())
        val sortOrder = "${CallLog.Calls.DATE} DESC LIMIT $safeLimit"

        val resolved = mutableListOf<ResolvedCallLogEntry>()

        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                resolved += ResolvedCallLogEntry(
                    id = cursor.getLong(0).toString(),
                    number = cursor.getString(1),
                    type = cursor.getInt(2),
                    startAtMillis = cursor.getLong(3),
                    durationSeconds = cursor.getLong(4),
                    displayName = cursor.getString(5)
                )
            }
        }

        resolved
    }
}
