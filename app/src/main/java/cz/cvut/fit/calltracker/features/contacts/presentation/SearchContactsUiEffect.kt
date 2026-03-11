package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface SearchContactsUiEffect {
    data class RequestPermission(val permission: String) : SearchContactsUiEffect
}