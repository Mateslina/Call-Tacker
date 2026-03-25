package cz.cvut.fit.calltracker.features.contacts.domain.model

data class ContactMatch(
    val lookupKey: String,
    val displayName: String?,
    val phoneNumber: String?
)