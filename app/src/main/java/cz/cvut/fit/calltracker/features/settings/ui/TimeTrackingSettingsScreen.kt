package cz.cvut.fit.calltracker.features.settings.ui

import TimeTrackingSettingsUiState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.ui.components.TimesmithOfflineBanner
import cz.cvut.fit.calltracker.core.ui.components.TimesmithProjectSelectionSection
import cz.cvut.fit.calltracker.core.ui.components.TimesmithTagSelectionSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeTrackingSettingsScreen(
    state: TimeTrackingSettingsUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onAutomaticCallSyncChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Timesmith settings") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRetryClick,
                        enabled = !state.isLoading && !state.isSaving
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh"
                        )
                    }
                }
            )
        }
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

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Default project")
                                    Text(
                                        "Used for calls that do not yet have a saved number mapping."
                                    )

                                    TimesmithProjectSelectionSection(
                                        selectedProjectId = state.selectedProjectId,
                                        projects = state.projects,
                                        onProjectSelected = onProjectSelected,
                                        title = "Project",
                                        noProjectLabel = "No project",
                                        searchPlaceholder = "Search projects",
                                        emptyMessage = "No matching projects."
                                    )
                                }
                            }
                        }

                        item {
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Default tags")
                                    Text(
                                        "These tags are added to a call when the number is not yet mapped to a specific project and tags."
                                    )

                                    if (state.tags.isEmpty()) {
                                        Text("No tags available.")
                                    } else {
                                        TimesmithTagSelectionSection(
                                            selectedTagIds = state.selectedTagIds,
                                            tags = state.tags,
                                            onTagToggled = onTagToggled,
                                            title = "Tags",
                                            searchPlaceholder = "Search tags",
                                            emptyMessage = "No matching tags."
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text("Billable by default") },
                                        supportingContent = {
                                            Text("When enabled, new call time entries are marked as billable by default.")
                                        },
                                        trailingContent = {
                                            Switch(
                                                checked = state.billable,
                                                onCheckedChange = onBillableChanged
                                            )
                                        }
                                    )

                                    HorizontalDivider()

                                    ListItem(
                                        headlineContent = { Text("Automatic call sync") },
                                        supportingContent = {
                                            Text(
                                                "If call export fails because of no internet connection, it is queued and sent automatically when the connection is restored."
                                            )
                                        },
                                        trailingContent = {
                                            Switch(
                                                checked = state.automaticCallSyncEnabled,
                                                onCheckedChange = onAutomaticCallSyncChanged
                                            )
                                        }
                                    )

                                    HorizontalDivider()

                                    ListItem(
                                        headlineContent = { Text("Pending exports") },
                                        supportingContent = {
                                            Text(
                                                if (state.pendingExportsCount == 0) {
                                                    "No pending exports."
                                                } else {
                                                    "${state.pendingExportsCount} pending exports in queue."
                                                }
                                            )
                                        }
                                    )

                                    HorizontalDivider()

                                    ListItem(
                                        headlineContent = { Text("Save") },
                                        supportingContent = {
                                            Text("These settings are used as fallback defaults for new calls.")
                                        },
                                        trailingContent = {
                                            Button(
                                                onClick = onSaveClick,
                                                enabled = !state.isSaving
                                            ) {
                                                if (state.isSaving) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null
                                                    )
                                                    Spacer(
                                                        modifier = Modifier.size(8.dp)
                                                    )
                                                    Text("Save")
                                                }
                                            }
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
}