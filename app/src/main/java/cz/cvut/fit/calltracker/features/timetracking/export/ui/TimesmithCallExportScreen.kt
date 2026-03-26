package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthUiState
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthContent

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
    onLoginEmailChanged: (String) -> Unit,
    onLoginPasswordChanged: (String) -> Unit,
    onLoginPasswordVisibilityToggle: () -> Unit,
    onLoginClick: () -> Unit,
    onLoginErrorDismiss: () -> Unit
) {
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
        }
    ) { innerPadding ->
        when {
            state.requiresLogin -> {
                TimesmithAuthContent(
                    state = authState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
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
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ReadOnlyField(
            label = "Contact",
            value = state.displayName.ifBlank { "Unknown contact" }
        )
        ReadOnlyField(
            label = "Number",
            value = state.number.ifBlank { "Unknown number" }
        )
        ReadOnlyField(
            label = "Calls",
            value = state.totalCallsCount.toString()
        )
        ReadOnlyField(
            label = "Pending export",
            value = state.pendingCallsCount.toString()
        )
        if (state.alreadyExportedCallsCount > 0) {
            ReadOnlyField(
                label = "Already exported",
                value = state.alreadyExportedCallsCount.toString()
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
            label = "Total duration",
            value = state.durationLabel
        )
    }
}

@Composable
private fun ReadOnlyField(
    label: String,
    value: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = label)
        AssistChip(
            onClick = {},
            label = { Text(value) }
        )
    }
}

@Composable
private fun BillableSection(
    billable: Boolean,
    onBillableChanged: (Boolean) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Billable")
        Switch(
            checked = billable,
            onCheckedChange = onBillableChanged
        )
    }
}

@Composable
private fun ProjectSection(
    selectedProjectId: String?,
    projects: List<TimesmithProject>,
    onProjectSelected: (String?) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Project")

        FilterChip(
            selected = selectedProjectId == null,
            onClick = { onProjectSelected(null) },
            label = { Text("No project") }
        )

        projects.forEach { project ->
            FilterChip(
                selected = selectedProjectId == project.id,
                onClick = { onProjectSelected(project.id) },
                label = { Text(project.name) }
            )
        }
    }
}

@Composable
private fun TagsSection(
    selectedTagIds: Set<String>,
    tags: List<TimesmithTag>,
    onTagToggled: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Tags")

        tags.forEach { tag ->
            FilterChip(
                selected = tag.id in selectedTagIds,
                onClick = { onTagToggled(tag.id) },
                label = { Text(tag.name) }
            )
        }
    }
}