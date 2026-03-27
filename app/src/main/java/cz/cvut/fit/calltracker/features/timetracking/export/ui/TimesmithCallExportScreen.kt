package cz.cvut.fit.calltracker.features.timetracking.export.ui

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.core.ui.TimesmithOfflineBanner
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthContent
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthUiState

private const val DESCRIPTION_MAX_LENGTH = 120

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimesmithCallExportScreen(
    state: TimesmithCallExportUiState,
    snackbarHostState: SnackbarHostState,
    authState: TimesmithAuthUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onCallSelectionToggled: (String) -> Unit,
    onSelectAllPending: () -> Unit,
    onUnselectAllPending: () -> Unit,
    onLoginEmailChanged: (String) -> Unit,
    onLoginPasswordChanged: (String) -> Unit,
    onLoginPasswordVisibilityToggle: () -> Unit,
    onLoginClick: () -> Unit,
    onLoginErrorDismiss: () -> Unit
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
                    Text(
                        if (state.isGroupExport) {
                            "Export calls to Timesmith"
                        } else {
                            "Export call to Timesmith"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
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
                state.requiresLogin -> {
                    TimesmithAuthContent(
                        state = authState,
                        modifier = Modifier.fillMaxSize(),
                        onEmailChange = {
                            if (authState.error != null) {
                                onLoginErrorDismiss()
                            }
                            onLoginEmailChanged(it)
                        },
                        onPasswordChange = {
                            if (authState.error != null) {
                                onLoginErrorDismiss()
                            }
                            onLoginPasswordChanged(it)
                        },
                        onPasswordVisibilityToggle = onLoginPasswordVisibilityToggle,
                        onLoginClick = onLoginClick
                    )
                }

                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.startTimeIso.isBlank() || state.endTimeIso.isBlank() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onRetryClick,
                            colors = actionButtonColors
                        ) {
                            Text("Try again")
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (state.isGroupExport) {
                            ExportGroupSummary(
                                state = state,
                                onCallSelectionToggled = onCallSelectionToggled,
                                onSelectAllPending = onSelectAllPending,
                                onUnselectAllPending = onUnselectAllPending
                            )
                        } else {
                            SingleCallSummaryCard(state = state)
                        }

                        DescriptionSection(
                            description = state.description,
                            onDescriptionChanged = { value ->
                                onDescriptionChanged(value.take(DESCRIPTION_MAX_LENGTH))
                            }
                        )

                        BillableSection(
                            billable = state.billable,
                            onBillableChanged = onBillableChanged
                        )

                        ProjectSection(
                            selectedProjectId = state.selectedProjectId,
                            projects = state.availableProjects,
                            onProjectSelected = onProjectSelected
                        )

                        TagsSection(
                            selectedTagIds = state.selectedTagIds,
                            tags = state.availableTags,
                            requiredTagId = state.requiredTagId,
                            requiredTagName = state.requiredTagName,
                            requiredTagHelpText = state.requiredTagHelpText,
                            onTagToggled = onTagToggled
                        )

                        Button(
                            onClick = onSaveClick,
                            enabled = !state.isSaving && state.selectedPendingCallsCount > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            colors = actionButtonColors,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = if (darkTheme) Color.Black else Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = when {
                                        state.isGroupExport && state.selectedPendingCallsCount > 0 ->
                                            "Export ${state.selectedPendingCallsCount} calls"
                                        state.isGroupExport ->
                                            "No calls selected"
                                        else ->
                                            "Export call"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleCallSummaryCard(
    state: TimesmithCallExportUiState
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                CallInfoIcon(
                    icon = Icons.Default.Person,
                    contentDescription = null
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = state.displayName.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = normalizePhoneNumberForDisplay(state.number),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            InfoRow(
                icon = Icons.Default.Event,
                label = "Call start",
                value = state.startLabel
            )

            InfoRow(
                icon = Icons.Default.AccessTime,
                label = "Duration",
                value = state.durationLabel
            )
        }
    }
}

@Composable
private fun ExportGroupSummary(
    state: TimesmithCallExportUiState,
    onCallSelectionToggled: (String) -> Unit,
    onSelectAllPending: () -> Unit,
    onUnselectAllPending: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                CallInfoIcon(
                    icon = Icons.Default.Person,
                    contentDescription = null
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = state.displayName.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = normalizePhoneNumberForDisplay(state.number),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            InfoRow(
                icon = Icons.Default.Phone,
                label = "Calls in a group",
                value = state.totalCallsCount.toString()
            )

            InfoRow(
                icon = Icons.Default.Check,
                label = "Pending export",
                value = state.pendingCallsCount.toString()
            )

            if (state.alreadyExportedCallsCount > 0) {
                InfoRow(
                    icon = Icons.Default.CloudDone,
                    label = "Already exported",
                    value = state.alreadyExportedCallsCount.toString()
                )
            }

            InfoRow(
                icon = Icons.Default.AccessTime,
                label = "Total duration",
                value = state.durationLabel
            )

            HorizontalDivider()

            val allPendingSelected =
                state.pendingCallsCount > 0 && !state.canSelectAllPending

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { expanded = !expanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )

                    Icon(
                        imageVector = if (expanded) {
                            Icons.Default.ExpandLess
                        } else {
                            Icons.Default.ExpandMore
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (expanded && state.pendingCallsCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))

                    CompactActionPill(
                        text = if (allPendingSelected) "Clear" else "All",
                        icon = if (allPendingSelected) Icons.Default.Close else Icons.Default.Check,
                        onClick = {
                            if (allPendingSelected) {
                                onUnselectAllPending()
                            } else {
                                onSelectAllPending()
                            }
                        }
                    )
                }
            }

            if (expanded) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.callItems,
                        key = { it.callLogId }
                    ) { item ->
                        GroupCallSelectableRow(
                            item = item,
                            isSelected = item.callLogId in state.selectedCallLogIds,
                            onClick = {
                                onCallSelectionToggled(item.callLogId)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCallSelectableRow(
    item: TimesmithExportCallItemUi,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val enabled = !item.isAlreadyExported
    val borderColor = when {
        item.isAlreadyExported -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        isSelected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.displayName.ifBlank { "Unknown" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = normalizePhoneNumberForDisplay(item.number),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.width(4.dp))

                Text(
                    text = item.formattedDateTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.width(10.dp))

                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.width(4.dp))

                Text(
                    text = item.formattedDuration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when {
            item.isAlreadyExported -> {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = "Already exported",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
            }

            isSelected -> {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected for export",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
            }

            else -> {
                Icon(
                    imageVector = Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Not selected",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
            }
        }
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
                Text("Export this call as billable work.")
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
            leadingDotColor = selectedProject?.color?.let(::parseApiColor),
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("Search projects") },
                        colors = exportFieldColors()
                    )

                    ProjectListRow(
                        name = "No project",
                        description = null,
                        color = null,
                        selected = selectedProjectId == null,
                        showEmptyCircle = true,
                        onClick = {
                            onProjectSelected(null)
                            expanded = false
                            searchQuery = ""
                        }
                    )

                    if (filteredProjects.isEmpty()) {
                        Text(
                            text = "No matching projects.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredProjects.forEach { project ->
                                ProjectListRow(
                                    name = project.name,
                                    description = project.description,
                                    color = project.color?.let(::parseApiColor),
                                    selected = project.id == selectedProjectId,
                                    showEmptyCircle = false,
                                    onClick = {
                                        onProjectSelected(project.id)
                                        expanded = false
                                        searchQuery = ""
                                    }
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
private fun TagsSection(
    selectedTagIds: Set<String>,
    tags: List<TimesmithTag>,
    requiredTagId: String?,
    requiredTagName: String,
    requiredTagHelpText: String,
    onTagToggled: (String) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showRequiredTagInfo by rememberSaveable { mutableStateOf(false) }

    val requiredTag = tags.firstOrNull { it.id == requiredTagId }
    val selectedOptionalTags = tags.filter { it.id in selectedTagIds && it.id != requiredTagId }
    val filteredAvailableTags = remember(tags, selectedTagIds, requiredTagId, searchQuery) {
        val trimmed = searchQuery.trim()
        tags.filter { tag ->
            tag.id != requiredTagId &&
                    tag.id !in selectedTagIds &&
                    (trimmed.isBlank() || tag.name.contains(trimmed, ignoreCase = true))
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Tags")

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            requiredTag?.let { tag ->
                RequiredSyncTagChip(
                    tag = tag,
                    onInfoClick = { showRequiredTagInfo = !showRequiredTagInfo }
                )
            } ?: run {
                RequiredSyncTagChip(
                    tag = TimesmithTag(
                        id = requiredTagId.orEmpty(),
                        name = requiredTagName,
                        color = null
                    ),
                    onInfoClick = { showRequiredTagInfo = !showRequiredTagInfo }
                )
            }

            selectedOptionalTags.forEach { tag ->
                SelectedTagChip(
                    tag = tag,
                    onRemoveClick = { onTagToggled(tag.id) }
                )
            }

            AddTagChip(
                expanded = expanded,
                onClick = { expanded = !expanded }
            )
        }

        AnimatedVisibility(visible = showRequiredTagInfo) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = requiredTagHelpText,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("Search tags") },
                        colors = exportFieldColors()
                    )

                    if (filteredAvailableTags.isEmpty()) {
                        Text(
                            text = "No matching tags.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredAvailableTags.forEach { tag ->
                                TagListRow(
                                    tag = tag,
                                    selected = false,
                                    onClick = {
                                        onTagToggled(tag.id)
                                        searchQuery = ""
                                        expanded = false
                                    }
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
private fun OutlinedSelectorField(
    icon: ImageVector,
    value: String,
    hasSelection: Boolean,
    leadingDotColor: Color?,
    showEmptyCircle: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val valueColor = if (hasSelection) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.width(10.dp))

        if (showEmptyCircle) {
            EmptyDot()
        } else {
            ColorDot(color = leadingDotColor)
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = value,
            modifier = Modifier.weight(1f),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.width(12.dp))

        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProjectListRow(
    name: String,
    description: String?,
    color: Color?,
    selected: Boolean,
    showEmptyCircle: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showEmptyCircle) {
            EmptyDot()
        } else {
            ColorDot(color = color)
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            description
                ?.takeIf { it.isNotBlank() }
                ?.let { value ->
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
        }

        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun RequiredSyncTagChip(
    tag: TimesmithTag,
    onInfoClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tag.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onInfoClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "?",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SelectedTagChip(
    tag: TimesmithTag,
    onRemoveClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tag.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        IconButton(
            onClick = onRemoveClick,
            modifier = Modifier.size(22.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove tag",
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun AddTagChip(
    expanded: Boolean,
    onClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (expanded) Icons.Default.Close else Icons.Default.Add,
            contentDescription = if (expanded) "Close tag selection" else "Open tag selection",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TagListRow(
    tag: TimesmithTag,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = tag.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )

        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun CompactActionPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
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
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        CallInfoIcon(
            icon = icon,
            contentDescription = label
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun CallInfoIcon(
    icon: ImageVector,
    contentDescription: String?
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ColorDot(
    color: Color?
) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color ?: MaterialTheme.colorScheme.outline)
    )
}

@Composable
private fun EmptyDot() {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .border(
                width = 1.4.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
    )
}

@Composable
private fun exportFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

private fun parseApiColor(raw: String?): Color? {
    val value = raw
        ?.trim()
        ?.removePrefix("#")
        ?.takeIf { it.length == 6 || it.length == 8 }
        ?: return null

    return runCatching {
        Color(AndroidColor.parseColor("#$value"))
    }.getOrNull()
}

private fun normalizePhoneNumberForDisplay(number: String): String {
    val digits = number.filter { it.isDigit() }

    return when {
        digits.length == 9 -> {
            "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 9)}"
        }

        digits.length == 12 && digits.startsWith("420") -> {
            "+420 ${digits.substring(3, 6)} ${digits.substring(6, 9)} ${digits.substring(9, 12)}"
        }

        number.isBlank() -> "Unknown number"
        else -> number.trim()
    }
}