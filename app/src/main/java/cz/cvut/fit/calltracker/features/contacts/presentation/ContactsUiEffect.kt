package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface ContactsUiEffect {
    data class RequestPermission(val permission: String) : ContactsUiEffect
}