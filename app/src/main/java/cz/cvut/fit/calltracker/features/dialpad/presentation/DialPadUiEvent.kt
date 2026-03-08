package cz.cvut.fit.calltracker.features.dialpad.presentation

sealed interface DialPadUiEvent {
    data class DigitPressed(val digit: String) : DialPadUiEvent
    data object BackspacePressed : DialPadUiEvent
    data object ClearPressed : DialPadUiEvent
    data object CallClicked : DialPadUiEvent
    data class PermissionResult(val granted: Boolean) : DialPadUiEvent
}