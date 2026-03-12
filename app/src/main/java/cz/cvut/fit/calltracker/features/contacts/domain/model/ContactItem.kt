package cz.cvut.fit.calltracker.features.contacts.domain.model

data class ContactItem(
    val id: String,
    val lookupKey: String,
    val displayName: String,
    val phoneNumber: String,
    val isFavorite: Boolean = false
)