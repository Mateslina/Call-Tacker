package cz.cvut.fit.calltracker.features.dialpad.presentation

sealed interface DialPadUiEffect {
    data class RequestPermission(val permission: String) : DialPadUiEffect
}