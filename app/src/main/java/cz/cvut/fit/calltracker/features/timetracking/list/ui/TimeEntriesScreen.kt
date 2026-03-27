package cz.cvut.fit.calltracker.features.timetracking.list.ui

import android.graphics.Color.parseColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.cvut.fit.calltracker.R
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTimeEntry
import cz.cvut.fit.calltracker.core.ui.components.TimesmithOfflineBanner
import cz.cvut.fit.calltracker.core.ui.theme.JetBrainsMono
import cz.cvut.fit.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME
import cz.cvut.fit.calltracker.features.timetracking.list.presentation.TimeEntriesUiState
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private enum class ConnectedCardPosition {
    Single,
    Top,
    Middle,
    Bottom
}

private data class TagDisplay(
    val id: String,
    val name: String,
    val color: Color?,
    val isSyncTag: Boolean
)

private data class TimeEntryDisplayItem(
    val entry: TimesmithTimeEntry,
    val title: String,
    val projectId: String?,
    val projectName: String,
    val projectColor: Color?,
    val tagIds: List<String>,
    val tags: List<TagDisplay>,
    val durationSeconds: Long,
    val startInstant: Instant?,
    val endInstant: Instant?,
    val day: LocalDate?,
    val billable: Boolean
)

private data class GroupedTimeEntry(
    val key: String,
    val primaryEntry: TimeEntryDisplayItem,
    val items: List<TimeEntryDisplayItem>,
    val totalDurationSeconds: Long,
    val groupStartTime: String,
    val groupEndTime: String
) {
    val count: Int get() = items.size
    val entryIds: List<String> get() = items.map { it.entry.id }
    val groupTitle: String get() = primaryEntry.title
}

private data class TimeEntrySection(
    val title: String,
    val day: LocalDate?,
    val items: List<GroupedTimeEntry>
)

private val LeadingSlotWidth = 42.dp
private val StatusBadgeMinHeight = 36.dp
private val CardHorizontalPadding = 24.dp
private val ContentGapAfterLeading = 12.dp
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
    onOpenGroupEdit: (
        primaryEntryId: String,
        entryIds: List<String>,
        groupTitle: String,
        groupStartTime: String,
        groupEndTime: String,
        groupDurationSeconds: Long
    ) -> Unit,
    onLoadMore: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val visibleSections = remember(
        state.entries,
        state.projects,
        state.tags,
        state.searchQuery
    ) {
        buildSections(
            entries = state.entries,
            projects = state.projects,
            tags = state.tags,
            searchQuery = state.searchQuery
        )
    }

    LaunchedEffect(
        listState,
        state.entries,
        state.canLoadMore,
        state.isLoading,
        state.isRefreshing,
        state.isLoadingMore
    ) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisibleIndex = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalCount = info.totalItemsCount
            lastVisibleIndex to totalCount
        }
            .map { (lastVisibleIndex, totalCount) ->
                totalCount > 0 && lastVisibleIndex >= totalCount - 4
            }
            .distinctUntilChanged()
            .collect { isNearEnd ->
                if (
                    isNearEnd &&
                    state.canLoadMore &&
                    !state.isLoading &&
                    !state.isRefreshing &&
                    !state.isLoadingMore
                ) {
                    onLoadMore(state.entries.lastOrNull()?.id)
                }
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(contentPadding)
        ) {
            if (state.isOffline) {
                TimesmithOfflineBanner()
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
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

                    state.errorTitle != null && state.entries.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TimeEntriesErrorState(
                                title = state.errorTitle,
                                description = state.errorDescription.orEmpty(),
                                onRetry = onRetry
                            )
                        }
                    }

                    state.entries.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyTimeEntriesState()
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "top_section") {
                                TimeEntriesTopSection(
                                    searchQuery = state.searchQuery,
                                    onSearchQueryChanged = onSearchQueryChanged,
                                    onOpenSettings = onOpenSettings
                                )
                            }

                            if (visibleSections.isEmpty()) {
                                item(key = "empty_search") {
                                    EmptySearchState(
                                        query = state.searchQuery
                                    )
                                }
                            } else {
                                visibleSections.forEach { section ->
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
                                    ) { group ->
                                        val isExpanded = expandedGroups[group.key] == true

                                        GroupedTimeEntryCard(
                                            group = group,
                                            isExpanded = isExpanded,
                                            onToggleExpanded = {
                                                expandedGroups[group.key] = !isExpanded
                                            },
                                            onEntryClick = onOpenEntry,
                                            onGroupEditClick = {
                                                onOpenGroupEdit(
                                                    group.primaryEntry.entry.id,
                                                    group.entryIds,
                                                    group.groupTitle,
                                                    group.groupStartTime,
                                                    group.groupEndTime,
                                                    group.totalDurationSeconds
                                                )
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
        }
    }
}

@Composable
private fun TimeEntriesTopSection(
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    var textFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(
            TextFieldValue(
                text = searchQuery,
                selection = TextRange(searchQuery.length)
            )
        )
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery != textFieldValue.text) {
            val newSelection = textFieldValue.selection.end.coerceAtMost(searchQuery.length)
            textFieldValue = TextFieldValue(
                text = searchQuery,
                selection = TextRange(newSelection)
            )
        }
    }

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
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Column(
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "Tracked calls",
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
            text = "Browse your exported call time entries",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
        )

        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                textFieldValue = newValue
                if (newValue.text != searchQuery) {
                    onSearchQueryChanged(newValue.text)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            placeholder = { Text("Search entries") },
            colors = textFieldColors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { keyboardController?.show() }
            ),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (textFieldValue.text.isNotBlank()) {
                    IconButton(
                        onClick = {
                            textFieldValue = TextFieldValue(
                                text = "",
                                selection = TextRange(0)
                            )
                            onSearchQueryChanged("")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search"
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun EmptyTimeEntriesState() {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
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
                text = "No tracked calls yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp)
            )

            Text(
                text = "Your tracked call time entries synchronized with Timesmith will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Text(
                text = "Export calls from Recents to start tracking.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun EmptySearchState(
    query: String
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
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
                text = "No matching entries",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp)
            )

            Text(
                text = "No tracked calls match \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun TimeEntriesErrorState(
    title: String,
    description: String,
    onRetry: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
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
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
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

            TextButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun GroupedTimeEntryCard(
    group: GroupedTimeEntry,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onEntryClick: (String) -> Unit,
    onGroupEditClick: () -> Unit
) {
    val expanded = isExpanded && group.count > 1

    Column(
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        TimeEntryListEntryCard(
            item = group.primaryEntry,
            onClick = {
                if (group.count > 1) {
                    onToggleExpanded()
                } else {
                    onEntryClick(group.primaryEntry.entry.id)
                }
            },
            onEditClick = {
                if (group.count > 1) {
                    onGroupEditClick()
                } else {
                    onEntryClick(group.primaryEntry.entry.id)
                }
            },
            durationText = formatDurationHms(group.totalDurationSeconds),
            position = if (expanded) ConnectedCardPosition.Top else ConnectedCardPosition.Single,
            showBottomDivider = expanded,
            groupCount = group.count.takeIf { it > 1 },
            isGroupExpanded = expanded
        )

        if (expanded) {
            group.items.forEachIndexed { index, item ->
                val isLast = index == group.items.lastIndex

                TimeEntryListEntryCard(
                    item = item,
                    onClick = { onEntryClick(item.entry.id) },
                    onEditClick = { onEntryClick(item.entry.id) },
                    durationText = formatDurationHms(item.durationSeconds),
                    position = if (isLast) {
                        ConnectedCardPosition.Bottom
                    } else {
                        ConnectedCardPosition.Middle
                    },
                    showBottomDivider = !isLast,
                    groupCount = null,
                    isGroupExpanded = false
                )
            }
        }
    }
}

@Composable
private fun TimeEntryListEntryCard(
    item: TimeEntryDisplayItem,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    durationText: String,
    position: ConnectedCardPosition,
    showBottomDivider: Boolean,
    groupCount: Int?,
    isGroupExpanded: Boolean
) {
    val shape = entryShape(position)

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            modifier = Modifier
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (groupCount != null) {
                        LeadingEntrySlot {
                            GroupCountExpandButton(
                                count = groupCount,
                                isExpanded = isGroupExpanded,
                                onClick = onClick
                            )
                        }

                        Spacer(modifier = Modifier.width(ContentGapAfterLeading))
                    }

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        DurationRow(
                            durationText = durationText,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        ProjectRow(
                            projectName = item.projectName,
                            projectColor = item.projectColor,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        if (item.tags.isNotEmpty()) {
                            TagsLine(
                                tags = item.tags,
                                modifier = Modifier.padding(top = 8.dp)
                            )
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

        IconButton(
            onClick = onEditClick,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-CardHorizontalPadding))
                .size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit time entry",
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun DurationRow(
    durationText: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = durationText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LeadingEntrySlot(
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.width(LeadingSlotWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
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
                .heightIn(min = StatusBadgeMinHeight)
                .defaultMinSize(minWidth = 36.dp)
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
private fun ProjectRow(
    projectName: String,
    projectColor: Color?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (projectColor != null) {
            Surface(
                modifier = Modifier.size(10.dp),
                shape = CircleShape,
                color = projectColor
            ) {}
        } else {
            Surface(
                modifier = Modifier.size(10.dp),
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {}
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = projectName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TagsLine(
    tags: List<TagDisplay>,
    modifier: Modifier = Modifier
) {
    val fallbackColor = MaterialTheme.colorScheme.onSurfaceVariant

    val text = remember(tags, fallbackColor) {
        buildAnnotatedString {
            tags.forEachIndexed { index, tag ->
                val dotColor = tag.color ?: fallbackColor

                withStyle(style = SpanStyle(color = dotColor)) {
                    append("●")
                }

                append(" ")

                withStyle(style = SpanStyle(color = fallbackColor)) {
                    append(tag.name)
                }

                if (index != tags.lastIndex) {
                    append("   ")
                }
            }
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.sell),
            contentDescription = null,
            tint = fallbackColor,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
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

private fun buildSections(
    entries: List<TimesmithTimeEntry>,
    projects: List<TimesmithProject>,
    tags: List<TimesmithTag>,
    searchQuery: String
): List<TimeEntrySection> {
    val projectMap = projects.associateBy { it.id }
    val tagMap = tags.associateBy { it.id }
    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)
    val yesterday = today.minusDays(1)

    val displayItems = entries.map { entry ->
        val startInstant = entry.startTime.toInstantOrNull()
        val endInstant = entry.endTime.toInstantOrNull()
        val day = startInstant?.atZone(zoneId)?.toLocalDate()
        val project = entry.projectId?.let(projectMap::get)

        val resolvedTags = entry.safeTagIds
            .mapNotNull { tagId ->
                tagMap[tagId]?.let { tag ->
                    TagDisplay(
                        id = tag.id,
                        name = tag.name,
                        color = tag.color.toComposeColorOrNull(),
                        isSyncTag = tag.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
                    )
                }
            }
            .sortedWith(
                compareBy<TagDisplay> { it.isSyncTag }
                    .thenBy { normalizeForSearch(it.name) }
            )

        val durationSeconds = entry.duration ?: 0L

        TimeEntryDisplayItem(
            entry = entry,
            title = entry.description.orEmpty().ifBlank { "Untitled activity" },
            projectId = entry.projectId,
            projectName = project?.name ?: "No project",
            projectColor = project?.color.toComposeColorOrNull(),
            tagIds = entry.safeTagIds.sorted(),
            tags = resolvedTags,
            durationSeconds = durationSeconds,
            startInstant = startInstant,
            endInstant = endInstant,
            day = day,
            billable = entry.billable
        )
    }

    val filtered = if (searchQuery.isBlank()) {
        displayItems
    } else {
        val needle = normalizeForSearch(searchQuery)

        displayItems.filter { item ->
            normalizeForSearch(item.title).contains(needle) ||
                    normalizeForSearch(item.projectName).contains(needle) ||
                    item.tags.any { normalizeForSearch(it.name).contains(needle) }
        }
    }

    return filtered
        .groupBy { item -> item.day }
        .map { (day, sectionItems) ->
            val sectionTitle = buildSectionTitle(
                day = day,
                today = today,
                yesterday = yesterday
            )

            val grouped = sectionItems
                .groupBy { item ->
                    buildString {
                        append(day?.toString() ?: "unknown_day")
                        append("|")
                        append(normalizeForSearch(item.title))
                        append("|")
                        append(item.projectId ?: "no_project")
                        append("|")
                        append(item.tagIds.joinToString(","))
                        append("|")
                        append(item.billable)
                    }
                }
                .values
                .map { groupItems ->
                    val sortedForDisplay = groupItems.sortedByDescending { it.startInstant ?: Instant.EPOCH }
                    val primary = sortedForDisplay.first()
                    val earliest = groupItems.minByOrNull { it.startInstant ?: Instant.MAX }
                    val latest = groupItems.maxByOrNull { it.endInstant ?: it.startInstant ?: Instant.EPOCH }

                    GroupedTimeEntry(
                        key = buildGroupStableKey(day, primary),
                        primaryEntry = primary,
                        items = sortedForDisplay,
                        totalDurationSeconds = sortedForDisplay.sumOf { it.durationSeconds },
                        groupStartTime = earliest?.entry?.startTime ?: primary.entry.startTime,
                        groupEndTime = latest?.entry?.endTime ?: latest?.entry?.startTime ?: primary.entry.endTime.orEmpty()
                    )
                }
                .sortedByDescending { it.primaryEntry.startInstant ?: Instant.EPOCH }

            TimeEntrySection(
                title = sectionTitle,
                day = day,
                items = grouped
            )
        }
        .sortedWith(
            compareBy<TimeEntrySection> { sectionOrder(it.day, today, yesterday) }
                .thenByDescending { it.day ?: LocalDate.MIN }
        )
}

private fun buildGroupStableKey(
    day: LocalDate?,
    item: TimeEntryDisplayItem
): String {
    return buildString {
        append(day?.toString() ?: "unknown_day")
        append("|")
        append(normalizeForSearch(item.title))
        append("|")
        append(item.projectId ?: "no_project")
        append("|")
        append(item.tagIds.joinToString(","))
        append("|")
        append(item.billable)
    }
}

private fun buildSectionTitle(
    day: LocalDate?,
    today: LocalDate,
    yesterday: LocalDate
): String {
    return when (day) {
        today -> "Today"
        yesterday -> "Yesterday"
        null -> "Unknown date"
        else -> day.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))
    }
}

private fun sectionOrder(
    day: LocalDate?,
    today: LocalDate,
    yesterday: LocalDate
): Int {
    return when (day) {
        today -> 0
        yesterday -> 1
        null -> 3
        else -> 2
    }
}

private fun String?.toInstantOrNull(): Instant? {
    val value = this?.takeIf { it.isNotBlank() } ?: return null
    return runCatching { Instant.parse(value) }.getOrNull()
}

private fun String?.toComposeColorOrNull(): Color? {
    val safe = this?.takeIf { it.isNotBlank() } ?: return null
    return runCatching { Color(parseColor(safe)) }.getOrNull()
}

private fun formatDurationHms(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

private fun normalizeForSearch(value: String): String {
    return Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        .lowercase(Locale.getDefault())
        .trim()
}
