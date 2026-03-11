package cz.cvut.fit.calltracker.features.contacts.data

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Normalizer
import javax.inject.Inject

class AndroidContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ContactsRepository {

    private data class CachedContact(
        val id: String,
        val lookupKey: String,
        val displayName: String,
        val phoneNumber: String,
        val normalizedName: String,
        val normalizedNumber: String
    )

    private var cachedContacts: List<CachedContact> = emptyList()
    private var cacheLoaded = false

    override suspend fun getAll(limit: Int): List<ContactItem> {
        ensureLoaded()

        return cachedContacts
            .take(limit)
            .map { it.toContactItem() }
    }

    override suspend fun search(query: String, limit: Int): List<ContactItem> {
        ensureLoaded()

        if (query.isBlank()) {
            return cachedContacts.take(limit).map { it.toContactItem() }
        }

        val normalizedQuery = normalizeForSearch(query)
        val digitsQuery = normalizePhone(query)

        return cachedContacts
            .asSequence()
            .filter {
                val nameMatch =
                    normalizedQuery.isNotBlank() &&
                            it.normalizedName.contains(normalizedQuery)

                val numberMatch =
                    digitsQuery.isNotBlank() &&
                            it.normalizedNumber.contains(digitsQuery)

                nameMatch || numberMatch
            }
            .take(limit)
            .map { it.toContactItem() }
            .toList()
    }

    override suspend fun getByLookupKey(lookupKey: String): ContactItem? {
        ensureLoaded()

        return cachedContacts
            .firstOrNull { it.lookupKey == lookupKey }
            ?.toContactItem()
    }

    suspend fun invalidateCache() {
        cacheLoaded = false
        cachedContacts = emptyList()
    }

    private suspend fun ensureLoaded() {
        if (cacheLoaded) return

        cachedContacts = loadContacts()
        cacheLoaded = true
    }

    private fun loadContacts(): List<CachedContact> {
        val resolver = context.contentResolver

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val sortOrder =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"

        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        ) ?: return emptyList()

        cursor.use { c ->

            val idIdx =
                c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val lookupIdx =
                c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            val nameIdx =
                c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx =
                c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            val unique = linkedMapOf<String, CachedContact>()

            while (c.moveToNext()) {

                val id = c.getString(idIdx).orEmpty()
                val lookupKey = c.getString(lookupIdx).orEmpty()
                val name = c.getString(nameIdx).orEmpty().ifBlank { "Unknown" }
                val number = c.getString(numIdx).orEmpty()

                if (id.isBlank() || lookupKey.isBlank() || number.isBlank()) continue

                val key = "$lookupKey|$number"
                if (unique.containsKey(key)) continue

                val normalizedName = normalizeForSearch(name)
                val normalizedNumber = normalizePhone(number)

                unique[key] = CachedContact(
                    id = id,
                    lookupKey = lookupKey,
                    displayName = name,
                    phoneNumber = number,
                    normalizedName = normalizedName,
                    normalizedNumber = normalizedNumber
                )
            }

            return unique.values.sortedBy { it.normalizedName }
        }
    }

    private fun CachedContact.toContactItem() =
        ContactItem(
            id = id,
            lookupKey = lookupKey,
            displayName = displayName,
            phoneNumber = phoneNumber
        )

    private fun normalizeForSearch(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
        return normalized
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
            .trim()
    }

    private fun normalizePhone(value: String): String {
        return value.filter { it.isDigit() }
    }
}