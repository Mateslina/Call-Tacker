package cz.cvut.fit.calltracker.features.recents.presentation

sealed interface RecentsUiEffect {
    data class RequestPermission(val permission: String) : RecentsUiEffect
    data class OpenContactDetail(val lookupKey: String) : RecentsUiEffect
}