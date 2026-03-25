package cz.cvut.fit.calltracker.features.recents.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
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
import cz.cvut.fit.calltracker.features.recents.presentation.GroupedRecentCall
import cz.cvut.fit.calltracker.features.recents.presentation.RecentCallKind
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsFilter
import cz.cvut.fit.calltracker.features.recents.presentation.durationLabel
import cz.cvut.fit.calltracker.features.recents.presentation.formatRecentDate
import cz.cvut.fit.calltracker.features.recents.presentation.recentCallMeta
import cz.cvut.fit.calltracker.features.recents.presentation.sectionTitleForDate

@Composable
internal fun RecentsTopSection(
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
internal fun EmptyRecentsState(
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
internal fun EmptyFilteredRecentsState(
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
internal fun RecentsFilterButton(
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
internal fun SelectedFilterPill(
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
internal fun LoadMoreSection(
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

@Composable
internal fun RecentCallCard(
    row: GroupedRecentCall,
    isExported: Boolean,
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

                    if (isExported) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Already exported",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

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
internal fun RecentEntryActionsSheet(
    entry: CallLogEntry,
    groupCount: Int,
    onDismiss: () -> Unit,
    onOpenContactDetail: () -> Unit,
    onCreateContact: () -> Unit,
    onAddToExistingContact: () -> Unit,
    onCopyNumber: () -> Unit,
    onSendSms: () -> Unit,
    onBlockNumber: () -> Unit,
    onExportToTimesmith: () -> Unit,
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

            RecentActionItem(
                icon = Icons.Default.AccessTime,
                title = "Export to Timesmith",
                onClick = onExportToTimesmith
            )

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
internal fun RecentActionItem(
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