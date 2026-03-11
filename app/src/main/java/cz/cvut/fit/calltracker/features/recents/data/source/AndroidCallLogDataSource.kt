package cz.cvut.fit.calltracker.features.recents.data.source

import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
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

        cursor.use { c ->
            val numberIdx = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val typeIdx = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val dateIdx = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durIdx = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)

            val result = ArrayList<CallLogEntry>(limit)

            while (c.moveToNext()) {
                val number = c.getString(numberIdx).orEmpty()

                result.add(
                    CallLogEntry(
                        number = number,
                        displayName = resolveContactName(number),
                        type = c.getInt(typeIdx),
                        dateMillis = c.getLong(dateIdx),
                        durationSeconds = c.getLong(durIdx)
                    )
                )
            }

            return result
        }
    }

    private fun resolveContactName(number: String): String? {
        if (number.isBlank()) return null

        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )

        val cursor = context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
            null,
            null,
            null
        ) ?: return null

        cursor.use { c ->
            if (!c.moveToFirst()) return null
            val nameIdx = c.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
            if (nameIdx < 0) return null
            return c.getString(nameIdx)
        }
    }
}