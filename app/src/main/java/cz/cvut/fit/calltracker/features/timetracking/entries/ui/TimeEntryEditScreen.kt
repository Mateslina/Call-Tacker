package cz.cvut.fit.calltracker.features.timetracking.entries.ui

import android.graphics.Color.parseColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.ui.TimesmithOfflineBanner
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DESCRIPTION_MAX_LENGTH = 120

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeEntryEditScreen(
    state: TimeEntryEditUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onStartTimeChanged: (String) -> Unit,
    onEndTimeChanged: (String) -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val actionButtonColors = ButtonDefaults.buttonColors(
        containerColor = if (darkTheme) Color.White else Color.Black,
        contentColor = if (darkTheme) Color.Black else Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(),
                title = {
                    Text("Time entry detail")
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        contentWindowInsets = WindowInsets.navigationBars
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isOffline) {
                TimesmithOfflineBanner()
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.entryId.isBlank() -> {
                    ErrorState(
                        title = "Time entry was not found",
                        description = "Missing item id.",
                        onRetryClick = onRetryClick
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        EntrySummaryCard(state = state)

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            tonalElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                DescriptionSection(
                                    description = state.description,
                                    onDescriptionChanged = onDescriptionChanged
                                )

                                BillableSection(
                                    billable = state.billable,
                                    onBillableChanged = onBillableChanged
                                )

                                DateTimeSection(
                                    startTime = state.startTime,
                                    endTime = state.endTime,
                                    onStartTimeChanged = onStartTimeChanged,
                                    onEndTimeChanged = onEndTimeChanged
                                )

                                ProjectSection(
                                    selectedProjectId = state.selectedProjectId,
                                    projects = state.projects,
                                    onProjectSelected = onProjectSelected
                                )

                                TagsSection(
                                    selectedTagIds = state.selectedTagIds,
                                    tags = state.tags,
                                    onTagToggled = onTagToggled
                                )

                                SaveSection(
                                    isSaving = state.isSaving,
                                    onSaveClick = onSaveClick,
                                    colors = actionButtonColors
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntrySummaryCard(
    state: TimeEntryEditUiState
) {
    val title = state.description.ifBlank { "Untitled activity" }

    Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = formatDurationLabel(state.startTime, state.endTime),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            SummaryInfoRow(
                icon = Icons.Outlined.Schedule,
                label = "Time",
                value = formatTimeRange(state.startTime, state.endTime)
            )

            SummaryInfoRow(
                icon = Icons.Outlined.CalendarToday,
                label = "Date",
                value = formatDateLabel(state.startTime)
            )
        }
    }
}

@Composable
private fun SummaryInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DescriptionSection(
    description: String,
    onDescriptionChanged: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Description")

        OutlinedTextField(
            value = description,
            onValueChange = { value ->
                onDescriptionChanged(
                    value
                        .replace("\n", " ")
                        .take(DESCRIPTION_MAX_LENGTH)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            maxLines = 1,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences
            ),
            placeholder = {
                Text("Timer description")
            },
            supportingText = {
                Text("${description.length}/$DESCRIPTION_MAX_LENGTH")
            },
            colors = exportFieldColors()
        )
    }
}

@Composable
private fun BillableSection(
    billable: Boolean,
    onBillableChanged: (Boolean) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = "Billable",
                    fontWeight = FontWeight.SemiBold
                )
            },
            supportingContent = {
                Text("Export this time entry as billable work.")
            },
            trailingContent = {
                Switch(
                    checked = billable,
                    onCheckedChange = onBillableChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.surface,
                        checkedTrackColor = MaterialTheme.colorScheme.onSurface,
                        checkedBorderColor = MaterialTheme.colorScheme.onSurface,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = Color.Transparent,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        )
    }
}

@Composable
private fun DateTimeSection(
    startTime: String,
    endTime: String,
    onStartTimeChanged: (String) -> Unit,
    onEndTimeChanged: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Time")

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = onStartTimeChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Start time") },
                    placeholder = { Text("2026-03-27T08:00:00Z") },
                    colors = exportFieldColors()
                )

                OutlinedTextField(
                    value = endTime,
                    onValueChange = onEndTimeChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("End time") },
                    placeholder = { Text("2026-03-27T08:30:00Z") },
                    colors = exportFieldColors()
                )
            }
        }
    }
}

@Composable
private fun ProjectSection(
    selectedProjectId: String?,
    projects: List<TimesmithProject>,
    onProjectSelected: (String?) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredProjects = remember(projects, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            projects
        } else {
            projects.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
    }

    val selectedProject = projects.firstOrNull { it.id == selectedProjectId }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Project")

        OutlinedSelectorField(
            icon = Icons.Default.BusinessCenter,
            value = selectedProject?.name ?: "No project",
            hasSelection = selectedProject != null,
            leadingDotColor = selectedProject?.color?.let{ parseApiColor(it)},
            showEmptyCircle = selectedProject == null,
            expanded = expanded,
            onClick = { expanded = !expanded }
        )

        AnimatedVisibility(visible = expanded) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = {
                            Text("Search projects")
                        },
                        colors = exportFieldColors()
                    )

                    SelectableItemRow(
                        title = "No project",
                        subtitle = "Use no project for this entry",
                        selected = selectedProject == null,
                        onClick = {
                            onProjectSelected(null)
                            expanded = false
                            searchQuery = ""
                        },
                        leadingDotColor = null,
                        showEmptyCircle = true,
                        isTop = true,
                        isBottom = filteredProjects.isEmpty()
                    )

                    filteredProjects.forEachIndexed { index, project ->
                        val isLast = index == filteredProjects.lastIndex
                        SelectableItemRow(
                            title = project.name,
                            subtitle = null,
                            selected = selectedProjectId == project.id,
                            onClick = {
                                onProjectSelected(project.id)
                                expanded = false
                                searchQuery = ""
                            },
                            leadingDotColor = project.color?.let{ parseApiColor(it)},
                            showEmptyCircle = false,
                            isTop = false,
                            isBottom = isLast
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagsSection(
    selectedTagIds: Set<String>,
    tags: List<TimesmithTag>,
    onTagToggled: (String) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredTags = remember(tags, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            tags
        } else {
            tags.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
    }

    val selectedNames = remember(tags, selectedTagIds) {
        tags.filter { it.id in selectedTagIds }.joinToString(", ") { it.name }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Tags")

        OutlinedSelectorField(
            icon = null,
            value = if (selectedNames.isBlank()) "No tags" else selectedNames,
            hasSelection = selectedTagIds.isNotEmpty(),
            leadingDotColor = null,
            showEmptyCircle = selectedTagIds.isEmpty(),
            expanded = expanded,
            onClick = { expanded = !expanded }
        )

        AnimatedVisibility(visible = expanded) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = {
                            Text("Search tags")
                        },
                        colors = exportFieldColors()
                    )

                    if (filteredTags.isEmpty()) {
                        Text(
                            text = "No tags found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    } else {
                        filteredTags.forEachIndexed { index, tag ->
                            val isLast = index == filteredTags.lastIndex
                            SelectableItemRow(
                                title = tag.name,
                                subtitle = null,
                                selected = selectedTagIds.contains(tag.id),
                                onClick = { onTagToggled(tag.id) },
                                leadingDotColor = tag.color?.let{ parseApiColor(it)},
                                showEmptyCircle = false,
                                isTop = index == 0,
                                isBottom = isLast
                            )
                        }
                    }
                }
            }
        }

        if (selectedTagIds.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.filter { it.id in selectedTagIds }.forEach { tag ->
                    SelectedTagPill(
                        label = tag.name,
                        color = tag.color?.let{ parseApiColor(it)},
                        onClick = { onTagToggled(tag.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveSection(
    isSaving: Boolean,
    onSaveClick: () -> Unit,
    colors: ButtonColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onSaveClick,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
            colors = colors,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current
                )
            } else {
                Text(
                    text = "Save changes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(
    title: String
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun OutlinedSelectorField(
    icon: ImageVector?,
    value: String,
    hasSelection: Boolean,
    leadingDotColor: Color?,
    showEmptyCircle: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    OutlinedTextField(
        value = value,
        onValueChange = {},
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        readOnly = true,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        leadingIcon = {
            when {
                leadingDotColor != null -> {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(
                                color = leadingDotColor,
                                shape = CircleShape
                            )
                    )
                }

                icon != null -> {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                showEmptyCircle -> {
                    Icon(
                        imageVector = Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Not selected",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        trailingIcon = {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null
            )
        },
        colors = exportFieldColors()
    )
}

@Composable
private fun SelectableItemRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    leadingDotColor: Color?,
    showEmptyCircle: Boolean,
    isTop: Boolean,
    isBottom: Boolean
) {
    val shape = connectedItemShape(
        isTop = isTop,
        isBottom = isBottom
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        tonalElevation = if (selected) 2.dp else 0.dp,
        color = if (selected) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                selected -> {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                leadingDotColor != null -> {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(
                                color = leadingDotColor,
                                shape = CircleShape
                            )
                    )
                }

                showEmptyCircle -> {
                    Icon(
                        imageVector = Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Not selected",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                else -> {
                    Icon(
                        imageVector = Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Not selected",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )

                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.size(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (!isBottom) {
        HorizontalDivider(
            color = DividerDefaults.color.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun SelectedTagPill(
    label: String,
    color: Color?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (color != null) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color = color, shape = CircleShape)
            )

            Spacer(modifier = Modifier.width(8.dp))
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ErrorState(
    title: String,
    description: String,
    onRetryClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(onClick = onRetryClick) {
                Text("Retry")
            }
        }
    }
}

private fun connectedItemShape(
    isTop: Boolean,
    isBottom: Boolean
): Shape {
    return when {
        isTop && isBottom -> RoundedCornerShape(16.dp)
        isTop -> RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        )

        isBottom -> RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = 16.dp,
            bottomEnd = 16.dp
        )

        else -> RoundedCornerShape(0.dp)
    }
}

@Composable
private fun exportFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.onSurface
)

private fun formatDurationLabel(
    startTime: String,
    endTime: String
): String {
    val start = parseInstant(startTime) ?: return "00:00:00"
    val end = parseInstant(endTime) ?: return "00:00:00"
    val seconds = Duration.between(start, end).seconds.coerceAtLeast(0L)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, remainingSeconds)
}

private fun formatTimeRange(
    startTime: String,
    endTime: String
): String {
    val zoneId = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    val start = parseInstant(startTime)?.atZone(zoneId)?.format(formatter) ?: "—"
    val end = parseInstant(endTime)?.atZone(zoneId)?.format(formatter) ?: "—"
    return "$start – $end"
}

private fun formatDateLabel(
    startTime: String
): String {
    val zoneId = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())
    return parseInstant(startTime)?.atZone(zoneId)?.format(formatter) ?: "Unknown date"
}

private fun parseInstant(value: String): Instant? {
    return runCatching { Instant.parse(value) }.getOrNull()
}

@Composable
private fun parseApiColor(value: String): Color {
    return runCatching {
        Color(parseColor(value))
    }.getOrDefault(MaterialTheme.colorScheme.outline)
}