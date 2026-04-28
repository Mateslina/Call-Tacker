package cz.jagu.calltracker.features.recents.presentation

import cz.jagu.calltracker.core.access.AppPermission
import cz.jagu.calltracker.features.recents.domain.model.CallLogEntry

sealed interface RecentsUiEffect {
    data class RequestPermission(val permission: AppPermission) : RecentsUiEffect
    data class OpenContactDetail(val lookupKey: String) : RecentsUiEffect
    data class OpenTimesmithExport(val entries: List<CallLogEntry>) : RecentsUiEffect
}