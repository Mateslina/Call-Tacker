package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface ContactsUiEvent {
    data object ScreenOpened : ContactsUiEvent
    data class PermissionResult(val granted: Boolean) : ContactsUiEvent
    data object RefreshRequested : ContactsUiEvent
    data class FavoriteClicked(val lookupKey: String) : ContactsUiEvent
    data object MessageShown : ContactsUiEvent
}