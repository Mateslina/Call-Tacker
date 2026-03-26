package cz.cvut.fit.calltracker.features.recents.data.source

import android.content.Context
import android.provider.CallLog
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidCallLogDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun loadCallsPage(
        offset: Int,
        limit: Int
    ): List<CallLogEntry> = withContext(Dispatchers.IO) {
        if (limit <= 0) return@withContext emptyList()

        val resolver = context.contentResolver

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        val cursor = resolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        ) ?: return@withContext emptyList()

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(CallLog.Calls._ID)
            val numberIdx = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val cachedNameIdx = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
            val typeIdx = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val dateIdx = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durationIdx = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)

            if (offset > 0 && !c.moveToPosition(offset - 1)) {
                return@withContext emptyList()
            }

            val result = ArrayList<CallLogEntry>(limit)

            while (c.moveToNext() && result.size < limit) {
                val number = c.getString(numberIdx).orEmpty()
                val cachedName = c.getString(cachedNameIdx)?.trim().orEmpty()

                result.add(
                    CallLogEntry(
                        id = c.getLong(idIdx).toString(),
                        number = number,
                        displayName = cachedName.ifBlank { null },
                        type = c.getInt(typeIdx),
                        dateMillis = c.getLong(dateIdx),
                        durationSeconds = c.getLong(durationIdx)
                    )
                )
            }

            result
        }
    }

    suspend fun deleteCallById(callLogId: String): Boolean = withContext(Dispatchers.IO) {
        if (callLogId.isBlank()) return@withContext false

        val rowsDeleted = context.contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            "${CallLog.Calls._ID} = ?",
            arrayOf(callLogId)
        )

        rowsDeleted > 0
    }
}