package cz.cvut.fit.calltracker.features.contacts.data

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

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

    private val contactChangesFlow = MutableStateFlow(0L)

    override fun observeContactChanges(): Flow<Long> = contactChangesFlow.asStateFlow()

    override suspend fun getAll(limit: Int): List<ContactItem> {
        ensureLoaded()
        return cachedContacts
            .take(limit)
            .map { it.toContactItem() }
    }

    override suspend fun search(query: String, limit: Int): List<ContactItem> {
        ensureLoaded()

        val normalizedQuery = normalizeForSearch(query)
        val digitsQuery = normalizePhone(query)

        if (normalizedQuery.isBlank() && digitsQuery.isBlank()) {
            return emptyList()
        }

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

    override suspend fun getByPhoneNumber(phoneNumber: String): ContactItem? {
        ensureLoaded()

        val normalizedTarget = normalizePhone(phoneNumber)
        if (normalizedTarget.isBlank()) return null

        return cachedContacts
            .asSequence()
            .firstOrNull { contact ->
                val candidate = contact.normalizedNumber
                candidate == normalizedTarget ||
                        candidate.endsWith(normalizedTarget) ||
                        normalizedTarget.endsWith(candidate)
            }
            ?.toContactItem()
    }

    override suspend fun invalidateCache() {
        cachedContacts = emptyList()
        cacheLoaded = false
    }

    override suspend fun deleteByLookupKey(lookupKey: String): Boolean = withContext(Dispatchers.IO) {
        if (lookupKey.isBlank()) return@withContext false

        val lookupUri = Uri.withAppendedPath(
            ContactsContract.Contacts.CONTENT_LOOKUP_URI,
            Uri.encode(lookupKey)
        )

        val resolvedUri = ContactsContract.Contacts.lookupContact(
            context.contentResolver,
            lookupUri
        ) ?: lookupUri

        val rowsDeleted = context.contentResolver.delete(resolvedUri, null, null)

        if (rowsDeleted > 0) {
            cachedContacts = emptyList()
            cacheLoaded = false
            contactChangesFlow.value = contactChangesFlow.value + 1
            true
        } else {
            false
        }
    }

    private suspend fun ensureLoaded() {
        if (cacheLoaded) return
        cachedContacts = withContext(Dispatchers.IO) { loadContacts() }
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
                c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val lookupIdx =
                c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            val nameIdx =
                c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIdx =
                c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

            val result = ArrayList<CachedContact>()
            val seen = HashSet<String>()

            while (c.moveToNext()) {
                val id = c.getString(idIdx).orEmpty()
                val lookupKey = c.getString(lookupIdx).orEmpty()
                val displayName = c.getString(nameIdx).orEmpty().trim()
                val phoneNumber = c.getString(numberIdx).orEmpty().trim()

                if (lookupKey.isBlank() || displayName.isBlank() || phoneNumber.isBlank()) {
                    continue
                }

                val uniqueKey = "$lookupKey|$phoneNumber"
                if (!seen.add(uniqueKey)) continue

                result.add(
                    CachedContact(
                        id = id,
                        lookupKey = lookupKey,
                        displayName = displayName,
                        phoneNumber = phoneNumber,
                        normalizedName = normalizeForSearch(displayName),
                        normalizedNumber = normalizePhone(phoneNumber)
                    )
                )
            }

            return result
        }
    }

    private fun CachedContact.toContactItem(): ContactItem {
        return ContactItem(
            id = id,
            lookupKey = lookupKey,
            displayName = displayName,
            phoneNumber = phoneNumber
        )
    }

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