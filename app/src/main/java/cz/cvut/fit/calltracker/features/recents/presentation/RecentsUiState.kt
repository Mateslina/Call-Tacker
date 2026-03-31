package cz.cvut.fit.calltracker.features.recents.presentation

import android.provider.CallLog
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

data class RecentsUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isSearchingAll: Boolean = false,
    val isSyncingExportedCalls: Boolean = false,
    val hasReadCallLogPermission: Boolean = false,
    val items: List<CallLogEntry> = emptyList(),
    val visibleItems: List<CallLogEntry> = emptyList(),
    val searchQuery: String = "",
    val directionFilter: CallDirectionFilter = CallDirectionFilter.ALL,
    val exportFilter: ExportStatusFilter = ExportStatusFilter.ALL,
    val exportedCallLogIds: Set<String> = emptySet(),
    val hasMoreToLoad: Boolean = true,
    val currentOffset: Int = 0,
    val resultsCountLabel: String = "0 calls",
    val emptyStateTitle: String = "No recent calls",
    val emptyStateDescription: String = "Your recent connected calls will appear here.",
    val message: String? = null
)

internal fun RecentsUiState.withDerivedValues(): RecentsUiState {
    val filtered = applyRecentsFilters(
        items = items,
        searchQuery = searchQuery,
        directionFilter = directionFilter,
        exportFilter = exportFilter,
        exportedCallLogIds = exportedCallLogIds
    )

    return copy(
        visibleItems = filtered,
        resultsCountLabel = if (searchQuery.isNotBlank()) {
            "${filtered.size} results"
        } else {
            "${filtered.size} calls"
        },
        emptyStateTitle = when {
            searchQuery.isNotBlank() -> "No matching calls"
            directionFilter != CallDirectionFilter.ALL && exportFilter != ExportStatusFilter.ALL ->
                "No calls match these filters"
            directionFilter != CallDirectionFilter.ALL ->
                "No ${directionFilter.label.lowercase()} calls"
            exportFilter == ExportStatusFilter.EXPORTED ->
                "No exported calls"
            exportFilter == ExportStatusFilter.NOT_EXPORTED ->
                "No calls ready to export"
            else -> "No recent calls"
        },
        emptyStateDescription = when {
            searchQuery.isNotBlank() ->
                "Try a different contact name or phone number."
            directionFilter != CallDirectionFilter.ALL || exportFilter != ExportStatusFilter.ALL ->
                "Try changing the selected filters."
            else ->
                "Your recent connected calls will appear here."
        }
    )
}

internal fun applyRecentsFilters(
    items: List<CallLogEntry>,
    searchQuery: String,
    directionFilter: CallDirectionFilter,
    exportFilter: ExportStatusFilter,
    exportedCallLogIds: Set<String>
): List<CallLogEntry> {
    val normalizedTextQuery = normalizeTextForSearch(searchQuery)
    val normalizedPhoneQuery = normalizePhoneForSearch(searchQuery)

    return items
        .asSequence()
        .filter { it.isDisplayableRecentCall() }
        .filter { entry ->
            when (directionFilter) {
                CallDirectionFilter.ALL -> true
                CallDirectionFilter.INCOMING -> entry.type == CallLog.Calls.INCOMING_TYPE
                CallDirectionFilter.OUTGOING -> entry.type == CallLog.Calls.OUTGOING_TYPE
            }
        }
        .filter { entry ->
            val isExported = entry.id in exportedCallLogIds
            when (exportFilter) {
                ExportStatusFilter.ALL -> true
                ExportStatusFilter.EXPORTED -> isExported
                ExportStatusFilter.NOT_EXPORTED -> !isExported
            }
        }
        .filter { entry ->
            entry.matchesSearch(
                normalizedTextQuery = normalizedTextQuery,
                normalizedPhoneQuery = normalizedPhoneQuery
            )
        }
        .toList()
}

private fun CallLogEntry.isDisplayableRecentCall(): Boolean {
    val isConnectedCall =
        type == CallLog.Calls.INCOMING_TYPE || type == CallLog.Calls.OUTGOING_TYPE

    return isConnectedCall && durationSeconds >= 1
}

private fun CallLogEntry.matchesSearch(
    normalizedTextQuery: String,
    normalizedPhoneQuery: String
): Boolean {
    if (normalizedTextQuery.isBlank() && normalizedPhoneQuery.isBlank()) {
        return true
    }

    val normalizedName = normalizeTextForSearch(displayName.orEmpty())
    val normalizedNumber = normalizePhoneForSearch(number)
    val formattedNormalizedNumber = normalizePhoneForSearch(formatPhoneNumberForDisplay(number))

    val matchesName = normalizedTextQuery.isNotBlank() &&
            normalizedName.contains(normalizedTextQuery)

    val matchesPhone = normalizedPhoneQuery.isNotBlank() && (
            normalizedNumber.contains(normalizedPhoneQuery) ||
                    formattedNormalizedNumber.contains(normalizedPhoneQuery)
            )

    return matchesName || matchesPhone
}