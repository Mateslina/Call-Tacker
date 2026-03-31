package cz.cvut.fit.calltracker.features.recents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.CallDirectionFilter
import cz.cvut.fit.calltracker.features.recents.presentation.ExportStatusFilter
import cz.cvut.fit.calltracker.features.recents.presentation.GroupedRecentCall
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiState
import cz.cvut.fit.calltracker.features.recents.presentation.buildRecentSections
import cz.cvut.fit.calltracker.features.recents.presentation.formatDuration
import cz.cvut.fit.calltracker.features.recents.presentation.formatPhoneNumberForDisplay
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private sealed interface SelectedRecentSheetTarget {
    data class Group(val group: GroupedRecentCall) : SelectedRecentSheetTarget
    data class Entry(val entry: CallLogEntry) : SelectedRecentSheetTarget
}

private const val INITIAL_EXPANDED_CHILDREN = 6
private const val EXPANDED_CHILDREN_STEP = 12
private const val EXPANSION_CHUNK_DELAY_MS = 40L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    contentPadding: PaddingValues,
    state: RecentsUiState,
    isTimesmithLoggedIn: Boolean,
    exportedCallsStore: ExportedCallsStore,
    onOpenSettings: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onDirectionFilterSelected: (CallDirectionFilter) -> Unit,
    onExportFilterSelected: (ExportStatusFilter) -> Unit,
    onCopyNumber: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onExportToTimesmith: (List<CallLogEntry>) -> Unit,
    onOpenTimeEntryDetail: (String) -> Unit,
    onOpenTimeEntryGroupDetail: (
        primaryEntryId: String,
        entryIds: List<String>,
        groupTitle: String,
        groupDurationSeconds: Long
    ) -> Unit,
    onPullToRefresh: () -> Unit,
    onReachedListEnd: () -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    val expandedVisibleCounts = remember { mutableStateMapOf<String, Int>() }
    val expansionLoadingStates = remember { mutableStateMapOf<String, Boolean>() }
    val listState = rememberLazyListState()
    var selectedSheetTarget by remember { mutableStateOf<SelectedRecentSheetTarget?>(null) }

    val sections = remember(state.visibleItems) {
        buildRecentSections(state.visibleItems)
    }

    val singleExportLabel = if (isTimesmithLoggedIn) {
        "Export to Timesmith"
    } else {
        "Log in first to export call to Timesmith"
    }

    fun exportedEntryIdFor(callLogId: String): String? {
        return exportedCallsStore.getExportedTimeEntryId(callLogId)
            ?.takeIf { it.isNotBlank() }
    }

    fun exportedEntryIdsForGroup(entries: List<CallLogEntry>): List<String> {
        return entries.mapNotNull { exportedEntryIdFor(it.id) }
    }

    fun canOpenExportedGroup(group: GroupedRecentCall): Boolean {
        if (group.entries.isEmpty()) return false
        if (!group.entries.all { it.id in state.exportedCallLogIds }) return false
        return exportedEntryIdsForGroup(group.entries).size == group.entries.size
    }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onMessageShown()
    }

    LaunchedEffect(
        listState,
        state.hasMoreToLoad,
        state.isLoading,
        state.isRefreshing,
        state.isLoadingMore,
        state.isSearchingAll,
        state.searchQuery
    ) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisibleIndex = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalCount = info.totalItemsCount
            lastVisibleIndex to totalCount
        }
            .map { (lastVisibleIndex, totalCount) ->
                totalCount > 0 && lastVisibleIndex >= totalCount - 5
            }
            .distinctUntilChanged()
            .collect { isNearEnd ->
                if (
                    isNearEnd &&
                    state.searchQuery.isBlank() &&
                    state.hasMoreToLoad &&
                    !state.isLoading &&
                    !state.isRefreshing &&
                    !state.isLoadingMore &&
                    !state.isSearchingAll
                ) {
                    onReachedListEnd()
                }
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { inner ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onPullToRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "top_bar") {
                    RecentsTopSection(
                        state = state,
                        onOpenSettings = onOpenSettings,
                        onSearchQueryChanged = onSearchQueryChanged,
                        onDirectionFilterSelected = onDirectionFilterSelected,
                        onExportFilterSelected = onExportFilterSelected
                    )
                }

                when {
                    !state.hasReadCallLogPermission -> {
                        item(key = "missing_permission") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MissingRecentsPermissionState(
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    state.isLoading && state.items.isEmpty() -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillParentMaxWidth()
                                    .padding(top = 80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    state.items.isEmpty() -> {
                        item(key = "empty_all") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyRecentsState(
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    state.visibleItems.isEmpty() -> {
                        item(key = "empty_filtered") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyFilteredRecentsState(
                                    title = state.emptyStateTitle,
                                    description = state.emptyStateDescription,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    else -> {
                        sections.forEach { section ->
                            item(key = "header_${section.title}") {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp)
                                )
                            }

                            items(
                                items = section.items,
                                key = { it.key }
                            ) { row ->
                                val isExpanded = expandedGroups[row.key] == true
                                val visibleExpandedEntries = expandedVisibleCounts[row.key] ?: 0
                                val isExpansionLoading = expansionLoadingStates[row.key] == true

                                LaunchedEffect(row.key, isExpanded, row.entries.size) {
                                    if (!isExpanded || row.entries.size <= 1) {
                                        expansionLoadingStates[row.key] = false
                                        return@LaunchedEffect
                                    }

                                    val initialCount = minOf(INITIAL_EXPANDED_CHILDREN, row.entries.size)
                                    if ((expandedVisibleCounts[row.key] ?: 0) < initialCount) {
                                        expandedVisibleCounts[row.key] = initialCount
                                    }

                                    var currentCount = expandedVisibleCounts[row.key] ?: initialCount
                                    expansionLoadingStates[row.key] = currentCount < row.entries.size

                                    while ((expandedGroups[row.key] == true) && currentCount < row.entries.size) {
                                        delay(EXPANSION_CHUNK_DELAY_MS)
                                        currentCount = minOf(
                                            currentCount + EXPANDED_CHILDREN_STEP,
                                            row.entries.size
                                        )
                                        expandedVisibleCounts[row.key] = currentCount
                                        expansionLoadingStates[row.key] = currentCount < row.entries.size
                                    }

                                    expansionLoadingStates[row.key] = false
                                }

                                RecentCallGroupCard(
                                    row = row,
                                    sectionTitle = section.title,
                                    isExpanded = isExpanded,
                                    isExported = row.entries.all { it.id in state.exportedCallLogIds },
                                    exportedCallLogIds = state.exportedCallLogIds,
                                    visibleExpandedEntries = visibleExpandedEntries,
                                    isExpansionLoading = isExpansionLoading,
                                    onToggleExpanded = {
                                        val newExpanded = !(expandedGroups[row.key] == true)
                                        expandedGroups[row.key] = newExpanded

                                        if (newExpanded) {
                                            expandedVisibleCounts[row.key] =
                                                minOf(INITIAL_EXPANDED_CHILDREN, row.entries.size)
                                            expansionLoadingStates[row.key] =
                                                row.entries.size > INITIAL_EXPANDED_CHILDREN
                                        } else {
                                            expandedVisibleCounts.remove(row.key)
                                            expansionLoadingStates.remove(row.key)
                                        }
                                    },
                                    onGroupActionsClick = {
                                        selectedSheetTarget = SelectedRecentSheetTarget.Group(row)
                                    },
                                    onEntryClick = { entry ->
                                        selectedSheetTarget = SelectedRecentSheetTarget.Entry(entry)
                                    }
                                )
                            }
                        }

                        if (state.isLoadingMore) {
                            item(key = "loading_more_footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (val target = selectedSheetTarget) {
        is SelectedRecentSheetTarget.Group -> {
            val group = target.group
            val entry = group.primaryEntry
            val canOpenWholeGroup = group.count > 1 && canOpenExportedGroup(group)
            val exportedGroupEntryIds = if (canOpenWholeGroup) {
                exportedEntryIdsForGroup(group.entries)
            } else {
                emptyList()
            }

            RecentEntryActionsSheet(
                entry = entry,
                titleOverride = if (group.count > 1) "Group actions" else null,
                subtitleOverride = if (group.count > 1) {
                    "${group.count} calls • ${formatDuration(group.totalDurationSeconds)} total"
                } else {
                    null
                },
                exportLabel = when {
                    canOpenWholeGroup -> "View corresponding time entry group"
                    group.count > 1 && isTimesmithLoggedIn -> "Export whole group to Timesmith"
                    group.count > 1 -> "Log in first to export calls to Timesmith"
                    exportedEntryIdFor(entry.id) != null -> "View corresponding time entry"
                    else -> singleExportLabel
                },
                onDismiss = { selectedSheetTarget = null },
                onCopyNumber = {
                    selectedSheetTarget = null
                    onCopyNumber(entry.number)
                },
                onSendSms = {
                    selectedSheetTarget = null
                    onSendSms(entry.number)
                },
                onExportToTimesmith = {
                    selectedSheetTarget = null

                    when {
                        canOpenWholeGroup && exportedGroupEntryIds.isNotEmpty() -> {
                            onOpenTimeEntryGroupDetail(
                                exportedGroupEntryIds.first(),
                                exportedGroupEntryIds,
                                entry.displayName?.takeIf { it.isNotBlank() }
                                    ?: formatPhoneNumberForDisplay(entry.number).ifBlank { "Tracked calls group" },
                                group.totalDurationSeconds
                            )
                        }

                        exportedEntryIdFor(entry.id) != null && group.count == 1 -> {
                            onOpenTimeEntryDetail(exportedEntryIdFor(entry.id).orEmpty())
                        }

                        else -> {
                            onExportToTimesmith(group.entries)
                        }
                    }
                }
            )
        }

        is SelectedRecentSheetTarget.Entry -> {
            val entry = target.entry
            val exportedEntryId = exportedEntryIdFor(entry.id)

            RecentEntryActionsSheet(
                entry = entry,
                exportLabel = if (exportedEntryId != null) {
                    "View corresponding time entry"
                } else {
                    singleExportLabel
                },
                onDismiss = { selectedSheetTarget = null },
                onCopyNumber = {
                    selectedSheetTarget = null
                    onCopyNumber(entry.number)
                },
                onSendSms = {
                    selectedSheetTarget = null
                    onSendSms(entry.number)
                },
                onExportToTimesmith = {
                    selectedSheetTarget = null
                    if (exportedEntryId != null) {
                        onOpenTimeEntryDetail(exportedEntryId)
                    } else {
                        onExportToTimesmith(listOf(entry))
                    }
                }
            )
        }

        null -> Unit
    }
}

@Composable
private fun MissingRecentsPermissionState(
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Box(
                        modifier = Modifier.padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Text(
                    text = "Call history permission is required",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 14.dp)
                )

                Text(
                    text = "Recents can only be shown after granting access to call history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}