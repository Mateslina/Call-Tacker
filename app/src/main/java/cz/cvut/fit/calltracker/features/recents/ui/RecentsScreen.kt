package cz.cvut.fit.calltracker.features.recents.ui

import android.provider.CallLog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecentsScreen(
    contentPadding: PaddingValues,
    state: RecentsUiState,
    onCallClick: (String) -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onMessageShown()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.items.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = null
                        )
                        Text(
                            text = "No recent calls yet",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "Recents",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        items(
                            items = state.items,
                            key = { "${it.number}-${it.dateMillis}-${it.type}" }
                        ) { item ->
                            RecentCallCard(
                                item = item,
                                onClick = { onCallClick(item.number) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCallCard(
    item: CallLogEntry,
    onClick: () -> Unit
) {
    val meta = recentCallMeta(item.type)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = meta.icon,
                contentDescription = meta.label,
                modifier = Modifier.padding(end = 12.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.displayName ?: item.number.ifBlank { "Unknown number" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )

                if (!item.displayName.isNullOrBlank()) {
                    Text(
                        text = item.number,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    text = meta.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Text(
                    text = formatRecentDate(item.dateMillis),
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = "Duration: ${formatDuration(item.durationSeconds)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            FilledTonalIconButton(
                onClick = onClick
            ) {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = "Call ${item.number}"
                )
            }
        }
    }
}

private data class RecentCallMeta(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun recentCallMeta(type: Int): RecentCallMeta =
    when (type) {
        CallLog.Calls.OUTGOING_TYPE -> RecentCallMeta("Outgoing", Icons.Default.CallMade)
        CallLog.Calls.INCOMING_TYPE -> RecentCallMeta("Incoming", Icons.Default.CallReceived)
        CallLog.Calls.MISSED_TYPE -> RecentCallMeta("Missed", Icons.Default.CallMissed)
        else -> RecentCallMeta("Other", Icons.Default.Call)
    }

private fun formatRecentDate(dateMillis: Long): String {
    val formatter = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(dateMillis))
}

private fun formatDuration(durationSeconds: Long): String {
    val minutes = durationSeconds / 60
    val seconds = durationSeconds % 60
    return if (minutes > 0) {
        "${minutes}m ${seconds}s"
    } else {
        "${seconds}s"
    }
}