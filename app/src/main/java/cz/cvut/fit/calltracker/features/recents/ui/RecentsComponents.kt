package cz.cvut.fit.calltracker.features.recents.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.CallDirectionFilter
import cz.cvut.fit.calltracker.features.recents.presentation.ExportStatusFilter
import cz.cvut.fit.calltracker.features.recents.presentation.GroupedRecentCall
import cz.cvut.fit.calltracker.features.recents.presentation.RecentCallKind
import cz.cvut.fit.calltracker.features.recents.presentation.RecentCallMeta
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiState
import cz.cvut.fit.calltracker.features.recents.presentation.durationLabel
import cz.cvut.fit.calltracker.features.recents.presentation.formatDuration
import cz.cvut.fit.calltracker.features.recents.presentation.formatPhoneNumberForDisplay
import cz.cvut.fit.calltracker.features.recents.presentation.formatRecentDate
import cz.cvut.fit.calltracker.features.recents.presentation.recentCallMeta
import cz.cvut.fit.calltracker.features.recents.presentation.sectionTitleForDate

private enum class ConnectedCardPosition {
    Single,
    Top,
    Middle,
    Bottom
}

private enum class RecentEntryLayoutMode {
    SingleCall,
    GroupSummary
}

private val LeadingSlotWidth = 42.dp
private val GroupBadgeMinHeight = 36.dp
private val StatusColumnHeight = 84.dp
private val StatusIconSize = 30.dp
private val FilterChipSpacing = 8.dp
private val CardHorizontalPadding = 24.dp
private val ContentGapAfterLeading = 12.dp
private val SideGap = 16.dp

@Composable
internal fun RecentsTopSection(
    state: RecentsUiState,
    onOpenSettings: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onDirectionFilterSelected: (CallDirectionFilter) -> Unit,
    onExportFilterSelected: (ExportStatusFilter) -> Unit
) {
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.onSurface,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.onSurface,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.onSurface,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Column(
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "Recents",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Time tracking settings"
                )
            }
        }

        Text(
            text = "Browse ${state.resultsCountLabel.lowercase()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
        )

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = textFieldColors,
            placeholder = {
                Text("Search calls")
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (state.searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSearchQueryChanged("") }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search"
                        )
                    }
                }
            }
        )

        if (state.isSearchingAll) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "Searching all calls…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        EqualWidthFillRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalSpacing = FilterChipSpacing
        ) {
            CallDirectionFilter.entries.forEach { filter ->
                val selected = state.directionFilter == filter

                FilterChip(
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    selected = selected,
                    onClick = { onDirectionFilterSelected(filter) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                        selectedLabelColor = MaterialTheme.colorScheme.surface,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.surface,
                        containerColor = Color.Transparent,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (filter) {
                                    CallDirectionFilter.ALL -> "All"
                                    else -> filter.label
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    leadingIcon = when (filter) {
                        CallDirectionFilter.INCOMING -> {
                            {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.CallReceived,
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        CallDirectionFilter.OUTGOING -> {
                            {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.CallMade,
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        CallDirectionFilter.ALL -> null
                    }
                )
            }
        }

        EqualWidthFillRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalSpacing = FilterChipSpacing
        ) {
            ExportStatusFilter.entries.forEach { filter ->
                val selected = state.exportFilter == filter

                FilterChip(
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    selected = selected,
                    onClick = { onExportFilterSelected(filter) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                        selectedLabelColor = MaterialTheme.colorScheme.surface,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.surface,
                        containerColor = Color.Transparent,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    leadingIcon = when (filter) {
                        ExportStatusFilter.EXPORTED -> {
                            {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        ExportStatusFilter.NOT_EXPORTED -> {
                            {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        ExportStatusFilter.ALL -> null
                    }
                )
            }
        }
    }
}

@Composable
private fun EqualWidthFillRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Layout(
        modifier = modifier,
        content = content
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            layout(constraints.minWidth, 0) {}
        } else {
            val spacingPx = horizontalSpacing.roundToPx()
            val childCount = measurables.size
            val totalSpacing = spacingPx * (childCount - 1)
            val availableWidth = (constraints.maxWidth - totalSpacing).coerceAtLeast(0)

            val minChildWidths = measurables.map { measurable ->
                measurable.maxIntrinsicWidth(constraints.maxHeight).coerceAtLeast(0)
            }

            val minRequiredWidth = minChildWidths.sum()
            val extraWidth = (availableWidth - minRequiredWidth).coerceAtLeast(0)
            val extraPerChild = if (childCount > 0) extraWidth / childCount else 0
            val remainder = if (childCount > 0) extraWidth % childCount else 0

            val childWidths = minChildWidths.mapIndexed { index, minWidth ->
                minWidth + extraPerChild + if (index < remainder) 1 else 0
            }

            val placeables = measurables.mapIndexed { index, measurable ->
                measurable.measure(
                    constraints.copy(
                        minWidth = childWidths[index],
                        maxWidth = childWidths[index]
                    )
                )
            }

            val rowHeight = placeables.maxOfOrNull { it.height } ?: 0

            layout(constraints.maxWidth, rowHeight) {
                var x = 0
                placeables.forEachIndexed { index, placeable ->
                    val y = (rowHeight - placeable.height) / 2
                    placeable.placeRelative(x, y)
                    x += placeable.width
                    if (index != placeables.lastIndex) {
                        x += spacingPx
                    }
                }
            }
        }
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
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
                text = "Your recent connected calls will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
internal fun EmptyFilteredRecentsState(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp)
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
internal fun RecentCallGroupCard(
    row: GroupedRecentCall,
    sectionTitle: String,
    isExpanded: Boolean,
    isExported: Boolean,
    exportedCallLogIds: Set<String>,
    visibleExpandedEntries: Int,
    isExpansionLoading: Boolean,
    onToggleExpanded: () -> Unit,
    onGroupActionsClick: () -> Unit,
    onEntryClick: (CallLogEntry) -> Unit
) {
    val primary = row.primaryEntry
    val groupExpanded = isExpanded && row.entries.size > 1

    Column(
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        RecentCallListEntryCard(
            entry = primary,
            sectionTitle = sectionTitle,
            isExported = isExported,
            onClick = {
                if (row.count > 1) {
                    onToggleExpanded()
                } else {
                    onEntryClick(primary)
                }
            },
            leadingTopContent = {
                if (row.count > 1) {
                    GroupLeadingStatusColumn(
                        count = row.count,
                        isExpanded = isExpanded,
                        isExported = isExported,
                        onToggleExpanded = onToggleExpanded
                    )
                }
            },
            trailingContent = {
                if (row.count > 1) {
                    IconButton(onClick = onGroupActionsClick) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Call actions"
                        )
                    }
                }
            },
            durationText = if (row.count > 1) {
                formatDuration(row.totalDurationSeconds)
            } else {
                durationLabel(
                    type = primary.type,
                    durationSeconds = primary.durationSeconds,
                    count = 1
                ).removePrefix("Duration ")
            },
            position = if (groupExpanded) ConnectedCardPosition.Top else ConnectedCardPosition.Single,
            showBottomDivider = groupExpanded,
            layoutMode = if (row.count > 1) {
                RecentEntryLayoutMode.GroupSummary
            } else {
                RecentEntryLayoutMode.SingleCall
            }
        )

        if (groupExpanded) {
            val displayedEntries = row.entries.take(visibleExpandedEntries)

            displayedEntries.forEachIndexed { index, entry ->
                val isLastVisible = index == displayedEntries.lastIndex
                val isActuallyLast =
                    visibleExpandedEntries >= row.entries.size && index == row.entries.lastIndex

                val position = when {
                    isActuallyLast -> ConnectedCardPosition.Bottom
                    else -> ConnectedCardPosition.Middle
                }

                RecentCallListEntryCard(
                    entry = entry,
                    sectionTitle = sectionTitle,
                    isExported = entry.id in exportedCallLogIds,
                    onClick = { onEntryClick(entry) },
                    durationText = durationLabel(
                        type = entry.type,
                        durationSeconds = entry.durationSeconds,
                        count = 1
                    ).removePrefix("Duration "),
                    position = position,
                    showBottomDivider = !isLastVisible || isExpansionLoading,
                    layoutMode = RecentEntryLayoutMode.SingleCall
                )
            }

            if (isExpansionLoading) {
                ExpansionLoadingRow(
                    isBottom = visibleExpandedEntries >= row.entries.size
                )
            }
        }
    }
}

@Composable
private fun RecentCallListEntryCard(
    entry: CallLogEntry,
    sectionTitle: String,
    isExported: Boolean,
    onClick: () -> Unit,
    durationText: String,
    position: ConnectedCardPosition,
    modifier: Modifier = Modifier,
    leadingTopContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    showBottomDivider: Boolean = false,
    layoutMode: RecentEntryLayoutMode = RecentEntryLayoutMode.SingleCall
) {
    val shape = entryShape(position)
    val meta = recentCallMeta(entry.type)

    val contactName = entry.displayName?.takeIf { it.isNotBlank() }
    val numberText = entry.number
        .takeIf { it.isNotBlank() }
        ?.let(::formatPhoneNumberForDisplay)
        ?: "Unknown number"

    val headlineText = when (layoutMode) {
        RecentEntryLayoutMode.SingleCall -> contactName ?: "Unknown"
        RecentEntryLayoutMode.GroupSummary -> contactName ?: "Unknown"
    }

    val secondaryText = numberText

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        tonalElevation = 2.dp,
        shadowElevation = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column {
            Row(
                modifier = Modifier.padding(
                    start = CardHorizontalPadding,
                    end = CardHorizontalPadding,
                    top = 14.dp,
                    bottom = 14.dp
                ),
                verticalAlignment = Alignment.Top
            ) {
                val shouldShowLeadingSlot =
                    leadingTopContent != null || layoutMode == RecentEntryLayoutMode.SingleCall

                if (shouldShowLeadingSlot) {
                    LeadingEntrySlot(
                        topContent = {
                            when (layoutMode) {
                                RecentEntryLayoutMode.GroupSummary -> {
                                    leadingTopContent?.invoke()
                                }

                                RecentEntryLayoutMode.SingleCall -> {
                                    Column(
                                        modifier = Modifier.height(StatusColumnHeight),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CallTypeIcon(meta = meta)
                                        ExportStateIcon(isExported = isExported)
                                    }
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.width(ContentGapAfterLeading))
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    DateDurationLine(
                        dateText = formatRecentDate(
                            entry.dateMillis,
                            sectionTitle = sectionTitle
                        ),
                        durationText = durationText,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.width(SideGap))

                Box(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    contentAlignment = Alignment.Center
                ) {
                    when (layoutMode) {
                        RecentEntryLayoutMode.SingleCall -> {
                            IconButton(onClick = onClick) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Call actions"
                                )
                            }
                        }

                        RecentEntryLayoutMode.GroupSummary -> {
                            trailingContent?.invoke()
                        }
                    }
                }
            }

            if (showBottomDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = CardHorizontalPadding)
                )
            }
        }
    }
}

@Composable
private fun DateDurationLine(
    dateText: String,
    durationText: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Event,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = Icons.Default.AccessTime,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = durationText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LeadingEntrySlot(
    topContent: @Composable (() -> Unit)
) {
    Column(
        modifier = Modifier.width(LeadingSlotWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        topContent()
    }
}

@Composable
private fun GroupLeadingStatusColumn(
    count: Int,
    isExpanded: Boolean,
    isExported: Boolean,
    onToggleExpanded: () -> Unit
) {
    Column(
        modifier = Modifier.height(StatusColumnHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        GroupCountExpandButton(
            count = count,
            isExpanded = isExpanded,
            onClick = onToggleExpanded
        )

        ExportStateIcon(isExported = isExported)
    }
}

@Composable
private fun RightStatusColumn(
    topContent: @Composable () -> Unit,
    bottomContent: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.height(StatusColumnHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        topContent()
        bottomContent()
    }
}

@Composable
private fun ExpansionLoadingRow(
    isBottom: Boolean
) {
    val shape = if (isBottom) {
        RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
    } else {
        RoundedCornerShape(0.dp)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        tonalElevation = 2.dp,
        shadowElevation = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(
                start = CardHorizontalPadding,
                end = CardHorizontalPadding,
                top = 14.dp,
                bottom = 14.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Loading more calls…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExportStateIcon(
    isExported: Boolean
) {
    Icon(
        imageVector = if (isExported) Icons.Default.CloudDone else Icons.Default.CloudOff,
        contentDescription = if (isExported) "Exported" else "Not exported",
        tint = if (isExported) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(StatusIconSize)
    )
}

@Composable
private fun GroupCountExpandButton(
    count: Int,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isExpanded) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.Transparent
    }
    val contentColor = if (isExpanded) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .widthIn(min = 36.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CallTypeIcon(
    meta: RecentCallMeta
) {
    Icon(
        imageVector = meta.icon,
        contentDescription = meta.label,
        tint = callTypeTint(meta.kind),
        modifier = Modifier.size(StatusIconSize)
    )
}

@Composable
private fun callTypeTint(kind: RecentCallKind): Color {
    val base = if (isSystemInDarkTheme()) Color.White else Color.Black
    return when (kind) {
        RecentCallKind.POSITIVE,
        RecentCallKind.NEGATIVE -> base
        RecentCallKind.NORMAL,
        RecentCallKind.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

private fun entryShape(position: ConnectedCardPosition): Shape {
    return when (position) {
        ConnectedCardPosition.Single -> RoundedCornerShape(22.dp)
        ConnectedCardPosition.Top -> RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        )

        ConnectedCardPosition.Middle -> RoundedCornerShape(0.dp)

        ConnectedCardPosition.Bottom -> RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = 22.dp,
            bottomEnd = 22.dp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentEntryActionsSheet(
    entry: CallLogEntry,
    onDismiss: () -> Unit,
    onCopyNumber: () -> Unit,
    onSendSms: () -> Unit,
    onExportToTimesmith: () -> Unit,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    exportLabel: String = "Export to Timesmith"
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            ListItem(
                headlineContent = {
                    Text(
                        text = titleOverride ?: (
                                entry.displayName?.takeIf { it.isNotBlank() }
                                    ?: formatPhoneNumberForDisplay(entry.number).ifBlank { "Unknown number" }
                                ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                supportingContent = {
                    Text(
                        text = subtitleOverride ?: buildString {
                            append(sectionTitleForDate(entry.dateMillis))
                            append(" • ")
                            append(
                                formatRecentDate(
                                    entry.dateMillis,
                                    sectionTitle = sectionTitleForDate(entry.dateMillis)
                                )
                            )
                        }
                    )
                },
                leadingContent = {
                    CallTypeIcon(meta = recentCallMeta(entry.type))
                }
            )

            HorizontalDivider()

            ActionSheetItem(
                icon = Icons.Default.CloudDone,
                label = exportLabel,
                onClick = onExportToTimesmith
            )

            ActionSheetItem(
                icon = Icons.Default.ContentCopy,
                label = "Copy number",
                onClick = onCopyNumber
            )

            ActionSheetItem(
                icon = Icons.Default.Message,
                label = "Send SMS",
                onClick = onSendSms
            )
        }
    }
}

@Composable
private fun ActionSheetItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(text = label)
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        }
    )
}