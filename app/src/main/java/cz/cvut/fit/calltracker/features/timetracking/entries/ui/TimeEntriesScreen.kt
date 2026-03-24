package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeEntriesScreen(
    state: TimeEntriesUiState,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onLoadMore: (String?) -> Unit
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Time entries") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Time tracking settings"
                        )
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(contentPadding)
        ) {
            when {
                state.isLoading && state.entries.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.entries.isEmpty() -> {
                    EmptyTimeEntriesState(
                        onRetry = onRetry
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        itemsIndexed(
                            items = state.entries,
                            key = { _, entry -> entry.id }
                        ) { index, entry ->
                            TimeEntryRow(
                                entry = entry,
                                onClick = { onOpenEntry(entry.id) }
                            )

                            if (index < state.entries.lastIndex) {
                                HorizontalDivider()
                            }

                            if (index == state.entries.lastIndex) {
                                onLoadMore(entry.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTimeEntriesState(
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Žádné call time entries",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = "Zatím nebyly nalezeny žádné dokončené hovory vykázané aplikací.",
                    style = MaterialTheme.typography.bodyMedium
                )

                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Obnovit")
                }
            }
        }
    }
}

@Composable
private fun TimeEntryRow(
    entry: TimesmithTimeEntry,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(
                text = entry.description.orEmpty().ifBlank { "Bez popisu" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = buildDateTimeRange(entry),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = buildMetaLine(entry),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        trailingContent = {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null
            )
        }
    )
}

private fun buildDateTimeRange(entry: TimesmithTimeEntry): String {
    val zoneId = ZoneId.systemDefault()
    val dateFormatter = DateTimeFormatter.ofPattern("d. M. yyyy", Locale.getDefault())
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    return runCatching {
        val start = Instant.parse(entry.startTime).atZone(zoneId)
        val end = entry.endTime?.let { Instant.parse(it).atZone(zoneId) }

        val date = start.format(dateFormatter)
        val startTime = start.format(timeFormatter)
        val endTime = end?.format(timeFormatter) ?: "—"

        "$date • $startTime–$endTime"
    }.getOrElse {
        entry.startTime
    }
}

private fun buildMetaLine(entry: TimesmithTimeEntry): String {
    val duration = entry.duration?.let(::formatDuration) ?: "bez délky"
    val billable = if (entry.billable) "billable" else "non-billable"
    return "$duration • $billable"
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        else -> "${seconds}s"
    }
}