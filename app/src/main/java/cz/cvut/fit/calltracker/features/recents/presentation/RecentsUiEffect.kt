package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

sealed interface RecentsUiEffect {
    data class RequestPermission(val permission: AppPermission) : RecentsUiEffect
    data class OpenContactDetail(val lookupKey: String) : RecentsUiEffect
    data class OpenTimesmithExport(val entries: List<CallLogEntry>) : RecentsUiEffect
}