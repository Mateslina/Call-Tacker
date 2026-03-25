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
    onExportToTimesmith: (CallLogEntry) -> Unit,
    onDeleteRecentGroup: (List<CallLogEntry>) -> Unit,
    onLoadMoreClick: () -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedGroup by remember { mutableStateOf<GroupedRecentCall?>(null) }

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
                            RecentCallCard(
                                row = row,
                                isExported = row.entries.any { it.id in state.exportedCallLogIds },
                                onClick = { selectedGroup = row },
                                onCallClick = { onCallClick(row.primaryEntry.number) }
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

    selectedGroup?.let { group ->
        val entry = group.primaryEntry

        RecentEntryActionsSheet(
            entry = entry,
            groupCount = group.count,
            onDismiss = { selectedGroup = null },
            onOpenContactDetail = {
                selectedGroup = null
                onOpenContactDetail(entry)
            },
            onCreateContact = {
                selectedGroup = null
                onCreateContact(entry.number)
            },
            onAddToExistingContact = {
                selectedGroup = null
                onAddToExistingContact(entry.number)
            },
            onCopyNumber = {
                selectedGroup = null
                onCopyNumber(entry.number)
            },
            onSendSms = {
                selectedGroup = null
                onSendSms(entry.number)
            },
            onBlockNumber = {
                selectedGroup = null
                onBlockNumber(entry.number)
            },
            onExportToTimesmith = {
                selectedGroup = null
                onExportToTimesmith(entry)
            },
            onDeleteRecent = {
                selectedGroup = null
                onDeleteRecentGroup(group.entries)
            }
        )
    }
}