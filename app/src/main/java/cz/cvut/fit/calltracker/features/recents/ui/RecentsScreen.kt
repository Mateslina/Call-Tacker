package cz.cvut.fit.calltracker.features.recents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.GroupedRecentCall
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsFilter
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiState
import cz.cvut.fit.calltracker.features.recents.presentation.buildRecentSections

private sealed interface SelectedRecentSheetTarget {
    data class Group(val group: GroupedRecentCall) : SelectedRecentSheetTarget
    data class Entry(val entry: CallLogEntry) : SelectedRecentSheetTarget
}

@Composable
fun RecentsScreen(
    contentPadding: PaddingValues,
    state: RecentsUiState,
    onCallClick: (String) -> Unit,
    onFilterSelected: (RecentsFilter) -> Unit,
    onOpenContactDetail: (CallLogEntry) -> Unit,
    onCreateContact: (String) -> Unit,
    onAddToExistingContact: (String) -> Unit,
    onCopyNumber: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onBlockNumber: (String) -> Unit,
    onExportToTimesmith: (List<CallLogEntry>) -> Unit,
    onDeleteRecentGroup: (List<CallLogEntry>) -> Unit,
    onLoadMoreClick: () -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    var selectedSheetTarget by remember { mutableStateOf<SelectedRecentSheetTarget?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onMessageShown()
    }

    val sections = remember(state.filteredItems) {
        buildRecentSections(state.filteredItems)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(contentPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "top_bar") {
                RecentsTopSection(
                    selectedFilter = state.selectedFilter,
                    onFilterSelected = onFilterSelected
                )
            }

            when {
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
                        EmptyRecentsState(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        )
                    }
                }

                state.filteredItems.isEmpty() -> {
                    item(key = "empty_filtered") {
                        EmptyFilteredRecentsState(
                            filter = state.selectedFilter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        )
                    }

                    if (state.canLoadMore || state.isLoadingMore) {
                        item(key = "load_more_filtered") {
                            LoadMoreSection(
                                isLoadingMore = state.isLoadingMore,
                                loadedCount = state.loadedCount,
                                onLoadMoreClick = onLoadMoreClick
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

                            RecentCallGroupCard(
                                row = row,
                                isExpanded = isExpanded,
                                isExported = row.entries.any { it.id in state.exportedCallLogIds },
                                exportedCallLogIds = state.exportedCallLogIds,
                                onToggleExpanded = {
                                    expandedGroups[row.key] = !isExpanded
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

                    if (state.canLoadMore || state.isLoadingMore) {
                        item(key = "load_more") {
                            LoadMoreSection(
                                isLoadingMore = state.isLoadingMore,
                                loadedCount = state.loadedCount,
                                onLoadMoreClick = onLoadMoreClick
                            )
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

            RecentEntryActionsSheet(
                entry = entry,
                titleOverride = if (group.count > 1) "Group actions" else null,
                subtitleOverride = if (group.count > 1) {
                    "${group.count} calls • ${formatDuration(group.totalDurationSeconds)} total"
                } else {
                    null
                },
                exportLabel = if (group.count > 1) "Export whole group to Timesmith" else "Export to Timesmith",
                deleteLabel = if (group.count > 1) "Delete group from recents" else "Delete from recents",
                onDismiss = { selectedSheetTarget = null },
                onOpenContactDetail = {
                    selectedSheetTarget = null
                    onOpenContactDetail(entry)
                },
                onCreateContact = {
                    selectedSheetTarget = null
                    onCreateContact(entry.number)
                },
                onAddToExistingContact = {
                    selectedSheetTarget = null
                    onAddToExistingContact(entry.number)
                },
                onCopyNumber = {
                    selectedSheetTarget = null
                    onCopyNumber(entry.number)
                },
                onSendSms = {
                    selectedSheetTarget = null
                    onSendSms(entry.number)
                },
                onBlockNumber = {
                    selectedSheetTarget = null
                    onBlockNumber(entry.number)
                },
                onExportToTimesmith = {
                    selectedSheetTarget = null
                    onExportToTimesmith(group.entries)
                },
                onDeleteRecent = {
                    selectedSheetTarget = null
                    onDeleteRecentGroup(group.entries)
                }
            )
        }

        is SelectedRecentSheetTarget.Entry -> {
            val entry = target.entry

            RecentEntryActionsSheet(
                entry = entry,
                onDismiss = { selectedSheetTarget = null },
                onOpenContactDetail = {
                    selectedSheetTarget = null
                    onOpenContactDetail(entry)
                },
                onCreateContact = {
                    selectedSheetTarget = null
                    onCreateContact(entry.number)
                },
                onAddToExistingContact = {
                    selectedSheetTarget = null
                    onAddToExistingContact(entry.number)
                },
                onCopyNumber = {
                    selectedSheetTarget = null
                    onCopyNumber(entry.number)
                },
                onSendSms = {
                    selectedSheetTarget = null
                    onSendSms(entry.number)
                },
                onBlockNumber = {
                    selectedSheetTarget = null
                    onBlockNumber(entry.number)
                },
                onExportToTimesmith = {
                    selectedSheetTarget = null
                    onExportToTimesmith(listOf(entry))
                },
                onDeleteRecent = {
                    selectedSheetTarget = null
                    onDeleteRecentGroup(listOf(entry))
                }
            )
        }

        null -> Unit
    }
}

private fun formatDuration(durationSeconds: Long): String {
    val safe = durationSeconds.coerceAtLeast(0L)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}