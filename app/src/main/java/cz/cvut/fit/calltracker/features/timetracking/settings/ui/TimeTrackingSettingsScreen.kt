package cz.cvut.fit.calltracker.features.timetracking.settings.ui

import TimeTrackingSettingsUiState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import cz.cvut.fit.calltracker.core.ui.components.ProjectSection
import cz.cvut.fit.calltracker.core.ui.components.TagsSection
import cz.cvut.fit.calltracker.core.ui.components.TimesmithOfflineBanner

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
                            contentDescription = "Zpět"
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
                            contentDescription = "Obnovit"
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
                                    Text("Výchozí projekt")
                                    Text(
                                        "Použije se pro hovory, u kterých ještě neexistuje mapování čísla."
                                    )

                                    ProjectSection(
                                        selectedProjectId = state.selectedProjectId,
                                        projects = state.projects,
                                        onProjectSelected = onProjectSelected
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
                                    Text("Výchozí tagy")
                                    Text(
                                        "Tagy se přidají k hovoru, pokud číslo ještě není spárované s konkrétním projektem a tagy."
                                    )

                                    if (state.tags.isEmpty()) {
                                        Text("Žádné tagy nejsou k dispozici.")
                                    } else {
                                        TagsSection(
                                            selectedTagIds = state.selectedTagIds,
                                            tags = state.tags,
                                            onTagToggled = onTagToggled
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
                                            Text("Zapnuté znamená, že nové call time entries budou standardně fakturovatelné.")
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
                                                "Když export hovoru selže kvůli internetu, uloží se do fronty a po připojení se automaticky odešle."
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
                                                    "Žádné čekající exporty."
                                                } else {
                                                    "${state.pendingExportsCount} čekajících exportů ve frontě."
                                                }
                                            )
                                        }
                                    )

                                    HorizontalDivider()

                                    ListItem(
                                        headlineContent = { Text("Uložení") },
                                        supportingContent = {
                                            Text("Nastavení se použije jako fallback pro nové hovory.")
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
                                                    androidx.compose.foundation.layout.Spacer(
                                                        modifier = Modifier.size(8.dp)
                                                    )
                                                    Text("Uložit")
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