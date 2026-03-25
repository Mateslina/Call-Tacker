package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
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
                title = { Text("Export call to Timesmith") },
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

                    OutlinedTextField(
                        value = state.description,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    ReadOnlyField(
                        label = "Start",
                        value = state.startLabel
                    )

                    ReadOnlyField(
                        label = "End",
                        value = state.endLabel
                    )

                    HorizontalDivider()

                    BillableSection(
                        billable = state.billable,
                        onBillableChanged = onBillableChanged
                    )

                    ProjectSection(
                        selectedProjectId = state.selectedProjectId,
                        availableProjectIds = state.availableProjects.map { it.id }.toSet(),
                        projects = state.availableProjects,
                        onProjectSelected = onProjectSelected
                    )

                    TagsSection(
                        selectedTagIds = state.selectedTagIds,
                        availableTagIds = state.availableTags.map { it.id }.toSet(),
                        tags = state.availableTags,
                        onTagToggled = onTagToggled
                    )

                    Button(
                        onClick = onSaveClick,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator()
                        } else {
                            Text("Export")
                        }
                    }
                }
            }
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
        readOnly = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun BillableSection(
    billable: Boolean,
    onBillableChanged: (Boolean) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Billing",
            style = MaterialTheme.typography.titleMedium
        )

        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (billable) "Billable" else "Non-billable",
                modifier = Modifier.weight(1f)
            )

            Switch(
                checked = billable,
                onCheckedChange = onBillableChanged
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectSection(
    selectedProjectId: String?,
    availableProjectIds: Set<String>,
    projects: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject>,
    onProjectSelected: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val effectiveSelectedProjectId =
        selectedProjectId?.takeIf { it in availableProjectIds }

    val selectedName = projects.firstOrNull { it.id == effectiveSelectedProjectId }?.name ?: "No project"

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
            OutlinedTextField(
                value = selectedName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Project") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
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
    availableTagIds: Set<String>,
    tags: List<cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag>,
    onTagToggled: (String) -> Unit
) {
    val effectiveSelectedTagIds = selectedTagIds.filter { it in availableTagIds }.toSet()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Tags",
            style = MaterialTheme.typography.titleMedium
        )

        if (tags.isEmpty()) {
            Text(
                text = "No tags available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.forEach { tag ->
                    FilterChip(
                        selected = tag.id in effectiveSelectedTagIds,
                        onClick = { onTagToggled(tag.id) },
                        label = { Text(tag.name) }
                    )
                }
            }
        }
    }
}