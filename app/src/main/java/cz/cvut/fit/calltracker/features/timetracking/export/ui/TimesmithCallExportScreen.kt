package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ListItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimesmithCallExportScreen(
    state: TimesmithCallExportUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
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
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            state.startTimeIso.isBlank() || state.endTimeIso.isBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Button(onClick = onRetryClick) {
                        Text("Try again")
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.isGroupExport) {
                        ExportGroupSummary(state = state)
                    } else {
                        ReadOnlyField(
                            label = "Number",
                            value = state.number.ifBlank { "Unknown number" }
                        )

                        if (state.displayName.isNotBlank()) {
                            ReadOnlyField(
                                label = "Contact",
                                value = state.displayName
                            )
                        }

                        ReadOnlyField(
                            label = "Start",
                            value = state.startLabel
                        )

                        ReadOnlyField(
                            label = "End",
                            value = state.endLabel
                        )

                        ReadOnlyField(
                            label = "Duration",
                            value = state.durationLabel
                        )
                    }

                    OutlinedTextField(
                        value = state.description,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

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
                        onTagToggled = onTagToggled
                    )

                    Button(
                        onClick = onSaveClick,
                        enabled = !state.isSaving && state.pendingCallsCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator()
                        } else {
                            Text(
                                when {
                                    state.isGroupExport && state.pendingCallsCount > 0 ->
                                        "Export ${state.pendingCallsCount} calls"
                                    state.isGroupExport ->
                                        "All calls already exported"
                                    else ->
                                        "Export"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportGroupSummary(
    state: TimesmithCallExportUiState
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Group summary",
                style = MaterialTheme.typography.titleMedium
            )

            ReadOnlyField(
                label = "Calls in group",
                value = state.totalCallsCount.toString()
            )

            ReadOnlyField(
                label = "Calls to export now",
                value = state.pendingCallsCount.toString()
            )

            if (state.alreadyExportedCallsCount > 0) {
                ReadOnlyField(
                    label = "Already exported",
                    value = state.alreadyExportedCallsCount.toString()
                )
            }

            ReadOnlyField(
                label = "Number",
                value = state.number.ifBlank { "Multiple numbers" }
            )

            if (state.displayName.isNotBlank()) {
                ReadOnlyField(
                    label = "Contact",
                    value = state.displayName
                )
            }

            ReadOnlyField(
                label = "First call",
                value = state.startLabel
            )

            ReadOnlyField(
                label = "Last call",
                value = state.endLabel
            )

            ReadOnlyField(
                label = "Total duration",
                value = state.durationLabel
            )
        }
    }
}

@Composable
private fun ReadOnlyField(
    label: String,
    value: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        readOnly = true
    )
}

@Composable
private fun BillableSection(
    billable: Boolean,
    onBillableChanged: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = {
            Text("Billable")
        },
        supportingContent = {
            Text("Use the same billable flag for all exported entries.")
        },
        trailingContent = {
            Switch(
                checked = billable,
                onCheckedChange = onBillableChanged
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectSection(
    selectedProjectId: String?,
    projects: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject>,
    onProjectSelected: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Project",
            style = MaterialTheme.typography.titleMedium
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            val selectedProjectName = projects
                .firstOrNull { it.id == selectedProjectId }
                ?.name
                ?: "No project"

            OutlinedTextField(
                value = selectedProjectName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Project") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("No project") },
                    onClick = {
                        expanded = false
                        onProjectSelected(null)
                    }
                )

                projects.forEach { project ->
                    DropdownMenuItem(
                        text = { Text(project.name) },
                        onClick = {
                            expanded = false
                            onProjectSelected(project.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TagsSection(
    selectedTagIds: Set<String>,
    tags: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag>,
    onTagToggled: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Tags",
            style = MaterialTheme.typography.titleMedium
        )

        if (tags.isEmpty()) {
            Text(
                text = "No tags available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tags.forEach { tag ->
                        FilterChip(
                            selected = selectedTagIds.contains(tag.id),
                            onClick = { onTagToggled(tag.id) },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }
        }
    }
}