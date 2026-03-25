package cz.cvut.fit.calltracker.features.contacts.data

import android.content.Context
import android.provider.ContactsContract
import androidx.core.database.getStringOrNull
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactMatch
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AndroidContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ContactsRepository {

    override suspend fun getByPhoneNumber(phoneNumber: String): ContactMatch? =
        withContext(Dispatchers.IO) {
            val trimmed = phoneNumber.trim()
            if (trimmed.isBlank()) return@withContext null

            val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon()
                .appendPath(trimmed)
                .build()

            val projection = arrayOf(
                ContactsContract.PhoneLookup.LOOKUP_KEY,
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.NUMBER
            )

            runCatching {
                context.contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null

                    val lookupKeyIndex =
                        cursor.getColumnIndex(ContactsContract.PhoneLookup.LOOKUP_KEY)
                    val displayNameIndex =
                        cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    val numberIndex =
                        cursor.getColumnIndex(ContactsContract.PhoneLookup.NUMBER)

                    val lookupKey =
                        if (lookupKeyIndex >= 0) cursor.getString(lookupKeyIndex) else null

                    if (lookupKey.isNullOrBlank()) return@use null

                    ContactMatch(
                        lookupKey = lookupKey,
                        displayName = if (displayNameIndex >= 0) {
                            cursor.getStringOrNull(displayNameIndex)
                        } else {
                            null
                        },
                        phoneNumber = if (numberIndex >= 0) {
                            cursor.getStringOrNull(numberIndex)
                        } else {
                            null
                        }
                    )
                }
            }.getOrNull()
        }
}