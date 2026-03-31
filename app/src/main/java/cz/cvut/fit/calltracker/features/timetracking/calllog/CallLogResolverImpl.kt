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
    ): ResolvedCallLogEntry? = withContext(Dispatchers.IO) {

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
        val sortOrder = "${CallLog.Calls.DATE} DESC LIMIT 1"

        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->

            if (!cursor.moveToFirst()) return@withContext null

            val id = cursor.getLong(0).toString()
            val number = cursor.getString(1)
            val type = cursor.getInt(2)
            val date = cursor.getLong(3)
            val duration = cursor.getLong(4)
            val name = cursor.getString(5)

            ResolvedCallLogEntry(
                id = id,
                number = number,
                type = type,
                startAtMillis = date,
                durationSeconds = duration,
                displayName = name
            )
        }
    }
}