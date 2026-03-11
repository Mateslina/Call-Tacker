package cz.cvut.fit.calltracker.features.telecom.contacts

import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import cz.cvut.fit.calltracker.features.telecom.model.CallerInfo
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallerInfoResolverImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : CallerInfoResolver {

    override fun resolve(number: String?): CallerInfo {
        if (number.isNullOrBlank()) {
            return CallerInfo()
        }

        val formattedNumber = formatNumber(number)
        val displayName = findDisplayName(number)

        return CallerInfo(
            rawNumber = number,
            formattedNumber = formattedNumber,
            displayName = displayName
        )
    }

    private fun formatNumber(number: String): String {
        return try {
            PhoneNumberUtils.formatNumber(number, Locale.getDefault().country) ?: number
        } catch (_: Exception) {
            number
        }
    }

    private fun findDisplayName(number: String): String? {
        val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon()
            .appendPath(number)
            .build()

        val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)

        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                extractDisplayName(cursor)
            }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun extractDisplayName(cursor: Cursor): String? {
        if (!cursor.moveToFirst()) return null

        val index = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
        if (index == -1) return null

        return cursor.getString(index)
    }
}