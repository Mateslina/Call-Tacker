package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface SearchContactsUiEvent {
    data object ScreenOpened : SearchContactsUiEvent
    data class PermissionResult(val granted: Boolean) : SearchContactsUiEvent
    data class QueryChanged(val value: String) : SearchContactsUiEvent
    data object RefreshRequested : SearchContactsUiEvent
    data object MessageShown : SearchContactsUiEvent
}