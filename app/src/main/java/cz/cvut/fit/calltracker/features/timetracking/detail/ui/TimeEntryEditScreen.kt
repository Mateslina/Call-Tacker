package cz.cvut.fit.calltracker.features.timetracking.detail.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.ui.components.TimesmithOfflineBanner
import cz.cvut.fit.calltracker.core.ui.components.TimesmithProjectSelectionSection
import cz.cvut.fit.calltracker.core.ui.components.TimesmithSectionTitle
import cz.cvut.fit.calltracker.core.ui.components.TimesmithTagSelectionSection
import cz.cvut.fit.calltracker.core.ui.components.timesmithSelectionFieldColors
import cz.cvut.fit.calltracker.features.timetracking.detail.presentation.TimeEntryEditUiState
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
        containerColor = if (darkTheme) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black,
        contentColor = if (darkTheme) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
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

                        DateTimeSection(
                            startTime = state.startTime,
                            endTime = state.endTime,
                            onStartTimeChanged = onStartTimeChanged,
                            onEndTimeChanged = onEndTimeChanged
                        )

                        TimesmithProjectSelectionSection(
                            selectedProjectId = state.selectedProjectId,
                            projects = state.projects,
                            onProjectSelected = onProjectSelected
                        )

                        TimesmithTagSelectionSection(
                            selectedTagIds = state.selectedTagIds,
                            tags = state.tags,
                            onTagToggled = onTagToggled
                        )

                        SaveSection(
                            isSaving = state.isSaving,
                            onSaveClick = onSaveClick,
                            colors = actionButtonColors
                        )

                        Spacer(modifier = Modifier.size(8.dp))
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = formatDurationLabel(state.startTime, state.endTime),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            InfoRow(
                icon = Icons.Default.Schedule,
                label = "Time",
                value = formatTimeRange(state.startTime, state.endTime)
            )

            InfoRow(
                icon = Icons.Default.CalendarToday,
                label = "Date",
                value = formatDateLabel(state.startTime)
            )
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
        TimesmithSectionTitle(title = "Description")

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
            colors = timesmithSelectionFieldColors()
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
                        uncheckedTrackColor = androidx.compose.ui.graphics.Color.Transparent,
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
        TimesmithSectionTitle(title = "Time")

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
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Start time") },
                    placeholder = { Text("2026-03-27T08:00:00Z") },
                    colors = timesmithSelectionFieldColors()
                )

                OutlinedTextField(
                    value = endTime,
                    onValueChange = onEndTimeChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("End time") },
                    placeholder = { Text("2026-03-27T08:30:00Z") },
                    colors = timesmithSelectionFieldColors()
                )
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
    Button(
        onClick = onSaveClick,
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
        colors = colors,
        shape = RoundedCornerShape(14.dp),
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

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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