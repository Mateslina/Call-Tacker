package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface ContactsUiEvent {
    data object ScreenOpened : ContactsUiEvent
    data class QueryChanged(val value: String) : ContactsUiEvent
    data class PermissionResult(val granted: Boolean) : ContactsUiEvent
    data object MessageShown : ContactsUiEvent
}