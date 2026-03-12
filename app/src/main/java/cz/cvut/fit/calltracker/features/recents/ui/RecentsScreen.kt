package cz.cvut.fit.calltracker.features.recents.ui

import android.provider.CallLog
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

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
                                onCallClick = { onCallClick(row.number) }
                            )
                        }
                    }
                }
            }
        }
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

private data class RecentSection(
    val title: String,
    val items: List<RecentCallRow>
)

private data class RecentCallRow(
    val key: String,
    val number: String,
    val displayName: String?,
    val type: Int,
    val dateMillis: Long,
    val durationSeconds: Long
)

private enum class RecentCallKind {
    NORMAL,
    POSITIVE,
    NEGATIVE,
    NEUTRAL
}

@Composable
private fun RecentCallCard(
    row: RecentCallRow,
    onCallClick: () -> Unit
) {
    val meta = recentCallMeta(row.type)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCallClick),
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
                Text(
                    text = row.displayName ?: row.number.ifBlank { "Unknown number" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!row.displayName.isNullOrBlank()) {
                    Text(
                        text = row.number,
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
                        text = durationLabel(row.type, row.durationSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = formatRecentDate(row.dateMillis),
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
                    contentDescription = "Call ${row.number}"
                )
            }
        }
    }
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

    val todayItems = ArrayList<RecentCallRow>()
    val yesterdayItems = ArrayList<RecentCallRow>()
    val earlierItems = ArrayList<RecentCallRow>()

    items.forEach { item ->
        val row = RecentCallRow(
            key = "${item.number}-${item.dateMillis}-${item.type}",
            number = item.number,
            displayName = item.displayName,
            type = item.type,
            dateMillis = item.dateMillis,
            durationSeconds = item.durationSeconds
        )

        val cal = Calendar.getInstance().apply { timeInMillis = item.dateMillis }
        val year = cal.get(Calendar.YEAR)
        val day = cal.get(Calendar.DAY_OF_YEAR)

        when {
            year == todayYear && day == todayDay -> todayItems.add(row)
            year == yesterdayYear && day == yesterdayDay -> yesterdayItems.add(row)
            else -> earlierItems.add(row)
        }
    }

    val sections = ArrayList<RecentSection>(3)
    if (todayItems.isNotEmpty()) sections.add(RecentSection("Today", todayItems))
    if (yesterdayItems.isNotEmpty()) sections.add(RecentSection("Yesterday", yesterdayItems))
    if (earlierItems.isNotEmpty()) sections.add(RecentSection("Earlier", earlierItems))
    return sections
}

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

private fun durationLabel(type: Int, durationSeconds: Long): String {
    return when (type) {
        CallLog.Calls.MISSED_TYPE -> "Not answered"
        CallLog.Calls.REJECTED_TYPE -> "Declined"
        CallLog.Calls.BLOCKED_TYPE -> "Blocked by system"
        else -> "Duration ${formatDuration(durationSeconds)}"
    }
}

private fun formatRecentDate(dateMillis: Long): String {
    val formatter = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(dateMillis))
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