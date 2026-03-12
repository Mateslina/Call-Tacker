package cz.cvut.fit.calltracker.features.recents.presentation

sealed interface RecentsUiEvent {
    data object ScreenOpened : RecentsUiEvent
    data class PermissionResult(val granted: Boolean) : RecentsUiEvent
    data class CallClicked(val number: String) : RecentsUiEvent
    data class FilterSelected(val filter: RecentsFilter) : RecentsUiEvent
    data object MessageShown : RecentsUiEvent
}