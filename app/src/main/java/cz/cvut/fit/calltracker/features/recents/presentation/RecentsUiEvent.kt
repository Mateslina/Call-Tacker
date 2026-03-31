package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

sealed interface RecentsUiEvent {
    data object ScreenOpened : RecentsUiEvent
    data object PullToRefreshRequested : RecentsUiEvent

    data class ReadCallLogPermissionResult(val granted: Boolean) : RecentsUiEvent
    data class ReadContactsPermissionResult(val granted: Boolean) : RecentsUiEvent

    data class OpenContactDetailRequested(val number: String) : RecentsUiEvent
    data class ExportToTimesmithRequested(val entries: List<CallLogEntry>) : RecentsUiEvent

    data class SearchQueryChanged(val query: String) : RecentsUiEvent
    data class DirectionFilterSelected(val filter: CallDirectionFilter) : RecentsUiEvent
    data class ExportFilterSelected(val filter: ExportStatusFilter) : RecentsUiEvent

    data class TimesmithLoginStateChanged(val isLoggedIn: Boolean) : RecentsUiEvent

    data object ReachedListEnd : RecentsUiEvent
    data object MessageShown : RecentsUiEvent
}