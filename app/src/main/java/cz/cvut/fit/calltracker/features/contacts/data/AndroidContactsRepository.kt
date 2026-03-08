package cz.cvut.fit.calltracker.features.contacts.data

import android.content.Context
import android.provider.ContactsContract
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ContactsRepository {

    override suspend fun search(query: String, limit: Int): List<ContactItem> {
        val resolver = context.contentResolver

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection: String?
        val selectionArgs: Array<String>?

        if (query.isBlank()) {
            selection = null
            selectionArgs = null
        } else {
            // match name OR number
            selection =
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR " +
                        "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
            val q = "%$query%"
            selectionArgs = arrayOf(q, q)
        }

        val sortOrder =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC LIMIT $limit"

        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        ) ?: return emptyList()

        cursor.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            val out = ArrayList<ContactItem>(limit)
            while (c.moveToNext()) {
                out.add(
                    ContactItem(
                        id = c.getString(idIdx),
                        displayName = c.getString(nameIdx) ?: "",
                        phoneNumber = c.getString(numIdx) ?: ""
                    )
                )
            }
            return out
        }
    }
}