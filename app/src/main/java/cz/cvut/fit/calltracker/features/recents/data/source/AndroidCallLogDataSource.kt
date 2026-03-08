package cz.cvut.fit.calltracker.features.recents.data.source

import android.content.Context
import android.provider.CallLog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

class AndroidCallLogDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun loadLastCalls(limit: Int): List<CallLogEntry> {
        val resolver = context.contentResolver

        val projection = arrayOf(
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )

        val cursor = resolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${CallLog.Calls.DATE} DESC LIMIT $limit"
        ) ?: return emptyList()

        cursor.use {
            val numberIdx = it.getColumnIndex(CallLog.Calls.NUMBER)
            val typeIdx = it.getColumnIndex(CallLog.Calls.TYPE)
            val dateIdx = it.getColumnIndex(CallLog.Calls.DATE)
            val durIdx = it.getColumnIndex(CallLog.Calls.DURATION)

            val result = ArrayList<CallLogEntry>(limit)
            while (it.moveToNext()) {
                result.add(
                    CallLogEntry(
                        number = it.getString(numberIdx),
                        type = it.getInt(typeIdx),
                        dateMillis = it.getLong(dateIdx),
                        durationSeconds = it.getLong(durIdx)
                    )
                )
            }
            return result
        }
    }
}