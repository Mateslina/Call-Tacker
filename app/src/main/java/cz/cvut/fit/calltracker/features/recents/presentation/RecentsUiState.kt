package cz.cvut.fit.calltracker.features.recents.presentation

import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry

data class RecentsUiState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val loadedCount: Int = 0,
    val hasReadCallLogPermission: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val items: List<CallLogEntry> = emptyList(),
    val selectedFilter: RecentsFilter = RecentsFilter.ALL,
    val exportedCallLogIds: Set<String> = emptySet(),
    val message: String? = null,
    val showSimPicker: Boolean = false,
    val simOptions: List<CallAccountItem> = emptyList()
) {
    val filteredItems: List<CallLogEntry>
        get() = items.filter { selectedFilter.matches(it.type) }

    val canShowRecentsContent: Boolean
        get() = hasReadCallLogPermission && isDefaultDialer
}