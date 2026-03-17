package cz.cvut.fit.calltracker.features.dialpad.presentation

import cz.cvut.fit.calltracker.core.access.AppPermission

sealed interface DialPadUiEffect {
    data class RequestPermission(val permission: AppPermission) : DialPadUiEffect
}