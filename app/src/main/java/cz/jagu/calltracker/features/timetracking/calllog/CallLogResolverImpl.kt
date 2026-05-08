package cz.jagu.calltracker.features.timetracking.calllog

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

        val sortOrder = "${CallLog.Calls.DATE} DESC"

        val resolved = mutableListOf<ResolvedCallLogEntry>()

        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(CallLog.Calls._ID)
            val numberIndex = cursor.getColumnIndex(CallLog.Calls.NUMBER)
            val typeIndex = cursor.getColumnIndex(CallLog.Calls.TYPE)
            val dateIndex = cursor.getColumnIndex(CallLog.Calls.DATE)
            val durationIndex = cursor.getColumnIndex(CallLog.Calls.DURATION)
            val cachedNameIndex = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)

            while (cursor.moveToNext() && resolved.size < safeLimit) {
                resolved += ResolvedCallLogEntry(
                    id = if (idIndex >= 0) cursor.getLong(idIndex).toString() else "",
                    number = if (numberIndex >= 0) cursor.getString(numberIndex) else null,
                    type = if (typeIndex >= 0) cursor.getInt(typeIndex) else 0,
                    startAtMillis = if (dateIndex >= 0) cursor.getLong(dateIndex) else 0L,
                    durationSeconds = if (durationIndex >= 0) cursor.getLong(durationIndex) else 0L,
                    displayName = if (cachedNameIndex >= 0) cursor.getString(cachedNameIndex) else null
                )
            }
        }

        resolved
    }
}