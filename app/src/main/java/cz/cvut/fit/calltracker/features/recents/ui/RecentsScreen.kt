package cz.cvut.fit.calltracker.features.recents.ui

import android.provider.CallLog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsFilter
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
            onDeleteRecent = {
                selectedGroup = null
                onDeleteRecentGroup(group.entries)
            }
        )
    }
}

@Composable
private fun RecentsTopSection(
    selectedFilter: RecentsFilter,
    onFilterSelected: (RecentsFilter) -> Unit
) {
    Column(
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Recents",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Recent activity and call history",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            RecentsFilterButton(
                selectedFilter = selectedFilter,
                onFilterSelected = onFilterSelected
            )
        }

        SelectedFilterPill(
            filter = selectedFilter,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun EmptyRecentsState(
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = "No recent calls yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp)
            )

            Text(
                text = "Your recent calls will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun EmptyFilteredRecentsState(
    filter: RecentsFilter,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Text(
                text = "No ${filter.label.lowercase()} calls",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp)
            )

            Text(
                text = "Choose another filter to see more call history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun RecentsFilterButton(
    selectedFilter: RecentsFilter,
    onFilterSelected: (RecentsFilter) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilledTonalIconButton(
            onClick = { expanded = true }
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = "Filter recents"
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            RecentsFilter.entries.forEach { filter ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (filter == selectedFilter) {
                                "✓ ${filter.label}"
                            } else {
                                filter.label
                            }
                        )
                    },
                    onClick = {
                        expanded = false
                        onFilterSelected(filter)
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectedFilterPill(
    filter: RecentsFilter,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
    ) {
        Text(
            text = "Showing: ${filter.label}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun LoadMoreSection(
    isLoadingMore: Boolean,
    loadedCount: Int,
    onLoadMoreClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Loaded $loadedCount recent calls",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isLoadingMore) {
                CircularProgressIndicator()
            } else {
                FilledTonalButton(
                    onClick = onLoadMoreClick
                ) {
                    Text("Load more")
                }
            }
        }
    }
}

private data class RecentSection(
    val title: String,
    val items: List<GroupedRecentCall>
)

private data class GroupedRecentCall(
    val primaryEntry: CallLogEntry,
    val entries: List<CallLogEntry>
) {
    val key: String =
        buildString {
            append(primaryEntry.id)
            append("_")
            append(primaryEntry.number)
            append("_")
            append(primaryEntry.type)
            append("_")
            append(entries.size)
        }

    val count: Int = entries.size
    val totalDurationSeconds: Long = entries.sumOf { it.durationSeconds }
}

private enum class RecentCallKind {
    NORMAL,
    POSITIVE,
    NEGATIVE,
    NEUTRAL
}

@Composable
private fun RecentCallCard(
    row: GroupedRecentCall,
    onClick: () -> Unit,
    onCallClick: () -> Unit
) {
    val entry = row.primaryEntry
    val meta = recentCallMeta(entry.type)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = when (meta.kind) {
                    RecentCallKind.POSITIVE -> MaterialTheme.colorScheme.primaryContainer
                    RecentCallKind.NEGATIVE -> MaterialTheme.colorScheme.errorContainer
                    RecentCallKind.NEUTRAL -> MaterialTheme.colorScheme.secondaryContainer
                    RecentCallKind.NORMAL -> MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                },
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = meta.icon,
                        contentDescription = meta.label,
                        tint = when (meta.kind) {
                            RecentCallKind.POSITIVE -> MaterialTheme.colorScheme.onPrimaryContainer
                            RecentCallKind.NEGATIVE -> MaterialTheme.colorScheme.onErrorContainer
                            RecentCallKind.NEUTRAL -> MaterialTheme.colorScheme.onSecondaryContainer
                            RecentCallKind.NORMAL -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.displayName ?: entry.number.ifBlank { "Unknown number" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (row.count > 1) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge {
                            Text(text = row.count.toString())
                        }
                    }
                }

                if (!entry.displayName.isNullOrBlank()) {
                    Text(
                        text = entry.number,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = meta.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = when (meta.kind) {
                            RecentCallKind.POSITIVE -> MaterialTheme.colorScheme.primary
                            RecentCallKind.NEGATIVE -> MaterialTheme.colorScheme.error
                            RecentCallKind.NEUTRAL -> MaterialTheme.colorScheme.secondary
                            RecentCallKind.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    Text(
                        text = " • ",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = durationLabel(
                            type = entry.type,
                            durationSeconds = if (row.count > 1) row.totalDurationSeconds else entry.durationSeconds,
                            count = row.count
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = formatRecentDate(
                        dateMillis = entry.dateMillis,
                        sectionTitle = sectionTitleForDate(entry.dateMillis)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                HorizontalDivider(
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            FilledTonalIconButton(
                onClick = onCallClick
            ) {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = "Call ${entry.number}"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentEntryActionsSheet(
    entry: CallLogEntry,
    groupCount: Int,
    onDismiss: () -> Unit,
    onOpenContactDetail: () -> Unit,
    onCreateContact: () -> Unit,
    onAddToExistingContact: () -> Unit,
    onCopyNumber: () -> Unit,
    onSendSms: () -> Unit,
    onBlockNumber: () -> Unit,
    onDeleteRecent: () -> Unit
) {
    val hasKnownContact = !entry.displayName.isNullOrBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = entry.displayName ?: entry.number.ifBlank { "Unknown number" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            if (!entry.displayName.isNullOrBlank()) {
                Text(
                    text = entry.number,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            if (groupCount > 1) {
                Text(
                    text = "$groupCount calls in this group",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.size(12.dp))

            if (hasKnownContact) {
                RecentActionItem(
                    icon = Icons.Default.Person,
                    title = "Open contact detail",
                    onClick = onOpenContactDetail
                )
            } else {
                RecentActionItem(
                    icon = Icons.Default.PersonAdd,
                    title = "Add to existing contact",
                    onClick = onAddToExistingContact
                )

                RecentActionItem(
                    icon = Icons.Default.PersonAdd,
                    title = "Create new contact",
                    onClick = onCreateContact
                )
            }

            RecentActionItem(
                icon = Icons.Default.ContentCopy,
                title = "Copy number",
                onClick = onCopyNumber
            )

            RecentActionItem(
                icon = Icons.Default.Message,
                title = "Send SMS",
                onClick = onSendSms
            )

            RecentActionItem(
                icon = Icons.Default.Block,
                title = "Block number",
                onClick = onBlockNumber
            )

            RecentActionItem(
                icon = Icons.Default.Delete,
                title = if (groupCount > 1) "Delete group from recents" else "Delete from recents",
                onClick = onDeleteRecent
            )
        }
    }
}

@Composable
private fun RecentActionItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(title)
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

private data class RecentCallMeta(
    val label: String,
    val icon: ImageVector,
    val kind: RecentCallKind
)

private fun buildRecentSections(items: List<CallLogEntry>): List<RecentSection> {
    val today = Calendar.getInstance()
    val todayYear = today.get(Calendar.YEAR)
    val todayDay = today.get(Calendar.DAY_OF_YEAR)

    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val yesterdayYear = yesterday.get(Calendar.YEAR)
    val yesterdayDay = yesterday.get(Calendar.DAY_OF_YEAR)

    val todayItems = ArrayList<CallLogEntry>()
    val yesterdayItems = ArrayList<CallLogEntry>()
    val earlierItems = ArrayList<CallLogEntry>()

    items.forEach { item ->
        val cal = Calendar.getInstance().apply { timeInMillis = item.dateMillis }
        val year = cal.get(Calendar.YEAR)
        val day = cal.get(Calendar.DAY_OF_YEAR)

        when {
            year == todayYear && day == todayDay -> todayItems.add(item)
            year == yesterdayYear && day == yesterdayDay -> yesterdayItems.add(item)
            else -> earlierItems.add(item)
        }
    }

    val sections = ArrayList<RecentSection>(3)

    if (todayItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Today",
                items = groupAdjacentRecentCalls(todayItems)
            )
        )
    }

    if (yesterdayItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Yesterday",
                items = groupAdjacentRecentCalls(yesterdayItems)
            )
        )
    }

    if (earlierItems.isNotEmpty()) {
        sections.add(
            RecentSection(
                title = "Earlier",
                items = groupAdjacentRecentCalls(earlierItems)
            )
        )
    }

    return sections
}

private fun groupAdjacentRecentCalls(items: List<CallLogEntry>): List<GroupedRecentCall> {
    if (items.isEmpty()) return emptyList()

    val grouped = ArrayList<GroupedRecentCall>()
    var currentGroup = mutableListOf(items.first())

    for (index in 1 until items.size) {
        val previous = currentGroup.last()
        val current = items[index]

        if (shouldGroupRecents(previous, current)) {
            currentGroup.add(current)
        } else {
            grouped.add(
                GroupedRecentCall(
                    primaryEntry = currentGroup.first(),
                    entries = currentGroup.toList()
                )
            )
            currentGroup = mutableListOf(current)
        }
    }

    grouped.add(
        GroupedRecentCall(
            primaryEntry = currentGroup.first(),
            entries = currentGroup.toList()
        )
    )

    return grouped
}

private fun shouldGroupRecents(
    first: CallLogEntry,
    second: CallLogEntry
): Boolean {
    return normalizePhoneNumber(first.number) == normalizePhoneNumber(second.number) &&
            first.type == second.type
}

private fun normalizePhoneNumber(number: String): String =
    number.filter { it.isDigit() || it == '+' }

private fun recentCallMeta(type: Int): RecentCallMeta =
    when (type) {
        CallLog.Calls.OUTGOING_TYPE -> RecentCallMeta(
            label = "Outgoing",
            icon = Icons.Default.CallMade,
            kind = RecentCallKind.POSITIVE
        )

        CallLog.Calls.INCOMING_TYPE -> RecentCallMeta(
            label = "Incoming",
            icon = Icons.Default.CallReceived,
            kind = RecentCallKind.NORMAL
        )

        CallLog.Calls.MISSED_TYPE -> RecentCallMeta(
            label = "Missed",
            icon = Icons.Default.CallMissed,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.REJECTED_TYPE -> RecentCallMeta(
            label = "Rejected",
            icon = Icons.Default.CallEnd,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.BLOCKED_TYPE -> RecentCallMeta(
            label = "Blocked",
            icon = Icons.Default.PhoneDisabled,
            kind = RecentCallKind.NEGATIVE
        )

        CallLog.Calls.VOICEMAIL_TYPE -> RecentCallMeta(
            label = "Voicemail",
            icon = Icons.Default.Voicemail,
            kind = RecentCallKind.NEUTRAL
        )

        CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> RecentCallMeta(
            label = "Answered elsewhere",
            icon = Icons.Default.Phone,
            kind = RecentCallKind.NEUTRAL
        )

        else -> RecentCallMeta(
            label = "Other",
            icon = Icons.Default.Call,
            kind = RecentCallKind.NORMAL
        )
    }

private fun durationLabel(
    type: Int,
    durationSeconds: Long,
    count: Int
): String {
    return when (type) {
        CallLog.Calls.MISSED_TYPE -> {
            if (count > 1) "$count missed calls" else "Not answered"
        }

        CallLog.Calls.REJECTED_TYPE -> {
            if (count > 1) "$count declined calls" else "Declined"
        }

        CallLog.Calls.BLOCKED_TYPE -> {
            if (count > 1) "$count blocked calls" else "Blocked by system"
        }

        else -> {
            val prefix = if (count > 1) "Total " else "Duration "
            prefix + formatDuration(durationSeconds)
        }
    }
}

private fun sectionTitleForDate(dateMillis: Long): String {
    val now = Calendar.getInstance()
    val todayYear = now.get(Calendar.YEAR)
    val todayDay = now.get(Calendar.DAY_OF_YEAR)

    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val yesterdayYear = yesterday.get(Calendar.YEAR)
    val yesterdayDay = yesterday.get(Calendar.DAY_OF_YEAR)

    val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val year = cal.get(Calendar.YEAR)
    val day = cal.get(Calendar.DAY_OF_YEAR)

    return when {
        year == todayYear && day == todayDay -> "Today"
        year == yesterdayYear && day == yesterdayDay -> "Yesterday"
        else -> "Earlier"
    }
}

private fun formatRecentDate(
    dateMillis: Long,
    sectionTitle: String
): String {
    val date = Date(dateMillis)

    return when (sectionTitle) {
        "Today" -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        "Yesterday" -> "Yesterday"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(date)
    }
}

private fun formatDuration(durationSeconds: Long): String {
    val hours = durationSeconds / 3600
    val minutes = (durationSeconds % 3600) / 60
    val seconds = durationSeconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}