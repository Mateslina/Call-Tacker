package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

sealed interface RecentsUiEvent {
    data object ScreenOpened : RecentsUiEvent

    data class ReadCallLogPermissionResult(val granted: Boolean) : RecentsUiEvent
    data class ReadContactsPermissionResult(val granted: Boolean) : RecentsUiEvent

    data class OpenContactDetailRequested(val number: String) : RecentsUiEvent
    data class ExportToTimesmithRequested(val entries: List<CallLogEntry>) : RecentsUiEvent
    data object LoadMoreClicked : RecentsUiEvent

    data class FilterSelected(val filter: RecentsFilter) : RecentsUiEvent
    data object MessageShown : RecentsUiEvent
}