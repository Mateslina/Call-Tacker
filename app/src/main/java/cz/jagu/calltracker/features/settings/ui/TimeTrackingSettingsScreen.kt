package cz.jagu.calltracker.features.settings.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cz.jagu.calltracker.core.access.AppPermission
import cz.jagu.calltracker.core.ui.components.TimesmithOfflineBanner
import cz.jagu.calltracker.core.ui.components.TimesmithProjectSelectionSection
import cz.jagu.calltracker.core.ui.components.TimesmithTagSelectionSection
import cz.jagu.calltracker.features.settings.domain.AppThemeMode
import cz.jagu.calltracker.features.settings.domain.TimeEntryTitleMode
import cz.jagu.calltracker.features.settings.presentation.TimeTrackingSettingsUiState
import cz.jagu.calltracker.features.timetracking.auth.presentation.TimesmithAuthUiState
import cz.jagu.calltracker.features.timetracking.auth.ui.TimesmithAuthScreen
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_HELP_TEXT
import cz.jagu.calltracker.features.timetracking.export.CALL_TRACKER_SYNC_TAG_NAME

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeTrackingSettingsScreen(
    state: TimeTrackingSettingsUiState,
    authState: TimesmithAuthUiState,
    snackbarHostState: SnackbarHostState,
    showLoginForm: Boolean,
    onShowLoginFormChanged: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    onLoginOverlayBackClick: () -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onAutomaticCallTrackingChanged: (Boolean) -> Unit,
    onBatteryOptimizationPromptCompleted: () -> Unit,
    onBatteryOptimizationSkipped: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onOpenAppBatterySettings: () -> Unit,
    onAppThemeModeChanged: (AppThemeMode) -> Unit,
    onTimeEntryTitleModeChanged: (TimeEntryTitleMode) -> Unit,
    onLogoutClick: () -> Unit,
    onClearCacheClick: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onGrantPermissionClick: (AppPermission) -> Unit,
    onRefreshMetadataClick: () -> Unit,
    onLoginEmailChanged: (String) -> Unit,
    onLoginPasswordChanged: (String) -> Unit,
    onLoginPasswordVisibilityToggle: () -> Unit,
    onLoginClick: () -> Unit,
    onLoginErrorDismiss: () -> Unit
) {
    if (showLoginForm) {
        TimesmithAuthScreen(
            state = authState,
            contentPadding = PaddingValues(0.dp),
            showTopBar = true,
            onBackClick = onLoginOverlayBackClick,
            onEmailChange = onLoginEmailChanged,
            onPasswordChange = onLoginPasswordChanged,
            onPasswordVisibilityToggle = onLoginPasswordVisibilityToggle,
            onLoginClick = onLoginClick,
            onDismissError = onLoginErrorDismiss
        )
        return
    }

    val requiredSyncTag = remember(state.tags) {
        state.tags.firstOrNull {
            it.name.equals(CALL_TRACKER_SYNC_TAG_NAME, ignoreCase = true)
        }
    }
    val context = LocalContext.current

    val primaryActionButtonColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val secondaryActionButtonColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface
    )

    val showLogoutDialog = remember { mutableStateOf(false) }
    val showClearCacheDialog = remember { mutableStateOf(false) }
    val showBatteryOptimizationDialog = remember { mutableStateOf(false) }

    if (showLogoutDialog.value) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog.value = false },
            title = { Text("Sign out from Timesmith?") },
            text = {
                Text("Your local app settings will stay saved. Cached Timesmith data will be cleared.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog.value = false
                        onLogoutClick()
                    }
                ) {
                    Text("Sign out")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog.value = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearCacheDialog.value) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog.value = false },
            title = { Text("Clear local cache?") },
            text = {
                Text("This clears cached Timesmith projects, tags, and tracked entries stored on the device. Your app settings stay saved.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog.value = false
                        onClearCacheClick()
                    }
                ) {
                    Text("Clear cache")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearCacheDialog.value = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBatteryOptimizationDialog.value) {
        AlertDialog(
            onDismissRequest = { showBatteryOptimizationDialog.value = false },
            title = { Text("Improve background tracking reliability?") },
            text = {
                Text(
                    "To keep automatic call tracking reliable throughout the day, set this app to Unrestricted or No restrictions in battery settings. Some phones may also require extra manufacturer-specific background settings."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatteryOptimizationDialog.value = false
                        onBatteryOptimizationPromptCompleted()
                        onOpenBatteryOptimizationSettings()
                    }
                ) {
                    Text("Open settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBatteryOptimizationDialog.value = false
                        onBatteryOptimizationSkipped()
                    }
                ) {
                    Text("Skip")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back"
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

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        SectionCard(
                            title = "Timesmith defaults",
                            description = "Used as fallback values when there is no saved number mapping yet."
                        ) {
                            if (state.isLoggedInToTimesmith) {
                                TimesmithProjectSelectionSection(
                                    selectedProjectId = state.selectedProjectId,
                                    projects = state.projects,
                                    onProjectSelected = onProjectSelected,
                                    title = "Timesmith default project",
                                    noProjectLabel = "No project",
                                    searchPlaceholder = "Search projects",
                                    emptyMessage = "No matching projects.",
                                    onRefreshClick = onRefreshMetadataClick,
                                    isRefreshing = state.isRefreshingMetadata
                                )

                                if (state.tags.isEmpty()) {
                                    Text(
                                        text = "No tags available.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                } else {
                                    TimesmithTagSelectionSection(
                                        selectedTagIds = state.selectedTagIds,
                                        tags = state.tags,
                                        onTagToggled = onTagToggled,
                                        title = "Timesmith default tags",
                                        searchPlaceholder = "Search tags",
                                        emptyMessage = "No matching tags.",
                                        requiredTagId = requiredSyncTag?.id,
                                        requiredTagName = CALL_TRACKER_SYNC_TAG_NAME,
                                        requiredTagHelpText = CALL_TRACKER_SYNC_TAG_HELP_TEXT
                                    )
                                }
                            } else {
                                Text(
                                    text = "Log in to Timesmith to load your projects and tags.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = { Text("Billable by default") },
                                    supportingContent = {
                                        Text("New call time entries start as billable unless a saved mapping overrides it.")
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
                                    headlineContent = { Text("Automatic call tracking") },
                                    supportingContent = {
                                        Text(
                                            if (state.automaticCallTrackingEnabled) {
                                                "Tracks calls automatically in the background and also sends the offline export queue automatically when the internet connection comes back."
                                            } else {
                                                "Automatic call tracking and automatic sending of the offline export queue are turned off."
                                            }
                                        )
                                    },
                                    trailingContent = {
                                        Switch(
                                            checked = state.automaticCallTrackingEnabled,
                                            onCheckedChange = { enabled ->
                                                if (
                                                    enabled &&
                                                    !state.isBatteryOptimizationIgnored &&
                                                    !state.batteryOptimizationPromptCompleted &&
                                                    !state.batteryOptimizationManuallySkipped
                                                ) {
                                                    showBatteryOptimizationDialog.value = true
                                                }
                                                onAutomaticCallTrackingChanged(enabled)
                                            }
                                        )
                                    }
                                )

                                HorizontalDivider()

                                ListItem(
                                    headlineContent = { Text("Pending offline exports") },
                                    supportingContent = {
                                        Text(
                                            if (state.pendingExportsCount == 0) {
                                                "No calls waiting for export."
                                            } else {
                                                "${state.pendingExportsCount} call(s) waiting in the export queue."
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (state.isBatteryOptimizationIgnored) {
                                                    Icons.Default.CheckCircle
                                                } else {
                                                    Icons.Default.BatterySaver
                                                },
                                                contentDescription = null,
                                                tint = if (state.isBatteryOptimizationIgnored) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Text(
                                                if (state.isBatteryOptimizationIgnored) {
                                                    "Battery optimization disabled"
                                                } else {
                                                    "Battery optimization"
                                                }
                                            )
                                        }
                                    },
                                    supportingContent = {
                                        val text = when {
                                            state.isBatteryOptimizationIgnored -> {
                                                "Recommended setting is active. Background tracking should stay more reliable on this device."
                                            }

                                            state.batteryOptimizationManuallySkipped -> {
                                                "Battery optimization may still limit background tracking. Set this app to Unrestricted or No restrictions for better reliability."
                                            }

                                            else -> {
                                                "For reliable background tracking, set this app to Unrestricted or No restrictions in battery settings."
                                            }
                                        }
                                        Text(text)
                                    }
                                )

                                HorizontalDivider()

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onBatteryOptimizationPromptCompleted()
                                            onOpenBatteryOptimizationSettings()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp),
                                        colors = primaryActionButtonColors
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BatterySaver,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Open battery settings")
                                    }

                                    Button(
                                        onClick = {
                                            onBatteryOptimizationPromptCompleted()
                                            onOpenAppBatterySettings()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp),
                                        colors = secondaryActionButtonColors
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInNew,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Open app battery page")
                                    }
                                }

                                HorizontalDivider()

                                ListItem(
                                    headlineContent = { Text("Background guidance") },
                                    supportingContent = {
                                        Text(
                                            "On some newer devices, you may also need to allow background activity or disable manufacturer battery restrictions manually."
                                        )
                                    }
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(
                            title = "Time entry title",
                            description = "Choose what is shown in generated time entry names."
                        ) {
                            if (state.accessState.hasReadContacts) {
                                EnumChoiceRow(
                                    title = "Contact name",
                                    selected = state.timeEntryTitleMode == TimeEntryTitleMode.CONTACT_NAME,
                                    onClick = {
                                        onTimeEntryTitleModeChanged(TimeEntryTitleMode.CONTACT_NAME)
                                    }
                                )

                                EnumChoiceRow(
                                    title = "Phone number",
                                    selected = state.timeEntryTitleMode == TimeEntryTitleMode.PHONE_NUMBER,
                                    onClick = {
                                        onTimeEntryTitleModeChanged(TimeEntryTitleMode.PHONE_NUMBER)
                                    }
                                )

                                EnumChoiceRow(
                                    title = "Both",
                                    subtitle = "Example: John Smith · +420 123 456 789",
                                    selected = state.timeEntryTitleMode == TimeEntryTitleMode.BOTH,
                                    onClick = {
                                        onTimeEntryTitleModeChanged(TimeEntryTitleMode.BOTH)
                                    }
                                )
                            } else {
                                Text(
                                    text = "Grant Contacts access to use contact names in generated time entry titles.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                EnumChoiceRow(
                                    title = "Phone number",
                                    selected = true,
                                    onClick = {
                                        onTimeEntryTitleModeChanged(TimeEntryTitleMode.PHONE_NUMBER)
                                    }
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(
                            title = "Appearance",
                            description = "Applied immediately across the app."
                        ) {
                            ThemeChips(
                                selected = state.appThemeMode,
                                onSelected = onAppThemeModeChanged
                            )
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                PermissionListRow(
                                    title = "Read phone state",
                                    granted = state.accessState.hasReadPhoneState,
                                    permission = AppPermission.ReadPhoneState,
                                    primaryActionButtonColors = primaryActionButtonColors,
                                    onGrantPermissionClick = onGrantPermissionClick
                                )

                                HorizontalDivider()

                                PermissionListRow(
                                    title = "Read call log",
                                    granted = state.accessState.hasReadCallLog,
                                    permission = AppPermission.ReadCallLog,
                                    primaryActionButtonColors = primaryActionButtonColors,
                                    onGrantPermissionClick = onGrantPermissionClick
                                )

                                HorizontalDivider()

                                PermissionListRow(
                                    title = "Read contacts",
                                    granted = state.accessState.hasReadContacts,
                                    permission = AppPermission.ReadContacts,
                                    primaryActionButtonColors = primaryActionButtonColors,
                                    onGrantPermissionClick = onGrantPermissionClick
                                )

                                HorizontalDivider()

                                PermissionListRow(
                                    title = "Notifications",
                                    granted = state.accessState.hasPostNotifications,
                                    permission = AppPermission.PostNotifications,
                                    primaryActionButtonColors = primaryActionButtonColors,
                                    onGrantPermissionClick = onGrantPermissionClick
                                )

                                HorizontalDivider()

                                ListItem(
                                    headlineContent = { Text("Open app settings") },
                                    supportingContent = {
                                        Text("Grant or revoke permissions in the Android system settings.")
                                    },
                                    trailingContent = {
                                        Button(
                                            onClick = onOpenAppSettings,
                                            colors = primaryActionButtonColors
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.OpenInNew,
                                                contentDescription = null
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text("Open")
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = { Text("Timesmith account") },
                                    supportingContent = {
                                        val line = when {
                                            state.isLoggedInToTimesmith && !state.timesmithUserEmail.isNullOrBlank() -> {
                                                listOfNotNull(
                                                    state.timesmithUserName?.takeIf { it.isNotBlank() },
                                                    state.timesmithUserEmail
                                                ).joinToString("\n")
                                            }

                                            state.isLoggedInToTimesmith -> "Connected"
                                            else -> "Not signed in"
                                        }

                                        Text(line)
                                    }
                                )

                                HorizontalDivider()

                                if (state.isLoggedInToTimesmith) {
                                    ListItem(
                                        headlineContent = { Text("Sign out") },
                                        supportingContent = {
                                            Text("Disconnect Timesmith on this device.")
                                        },
                                        trailingContent = {
                                            Button(
                                                onClick = { showLogoutDialog.value = true },
                                                colors = primaryActionButtonColors
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ExitToApp,
                                                    contentDescription = null
                                                )
                                                Spacer(modifier = Modifier.size(8.dp))
                                                Text("Sign out")
                                            }
                                        }
                                    )
                                } else {
                                    ListItem(
                                        headlineContent = { Text("Log in") },
                                        supportingContent = {
                                            Text("Connect Timesmith on this device.")
                                        },
                                        trailingContent = {
                                            Button(
                                                onClick = { onShowLoginFormChanged(true) },
                                                colors = primaryActionButtonColors
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Login,
                                                    contentDescription = null
                                                )
                                                Spacer(modifier = Modifier.size(8.dp))
                                                Text("Log in")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = { Text("Clear local cache") },
                                    supportingContent = {
                                        Text("Clears cached Timesmith projects, tags, and tracked entries. Your settings stay saved.")
                                    },
                                    trailingContent = {
                                        Button(
                                            onClick = { showClearCacheDialog.value = true },
                                            colors = primaryActionButtonColors
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CleaningServices,
                                                contentDescription = null
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text("Clear")
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    modifier = Modifier.clickable {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(PRIVACY_POLICY_URL)
                                            )
                                        )
                                    },
                                    headlineContent = { Text("Privacy Policy") },
                                    supportingContent = {
                                        Text("View how CallTracker uses call, contact and Timesmith data.")
                                    },
                                    trailingContent = {
                                        Icon(
                                            imageVector = Icons.Default.OpenInNew,
                                            contentDescription = null
                                        )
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
private fun PermissionListRow(
    title: String,
    granted: Boolean,
    permission: AppPermission,
    primaryActionButtonColors: ButtonColors,
    onGrantPermissionClick: (AppPermission) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Text(permissionLabel(granted))
        },
        trailingContent = {
            if (granted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null
                )
            } else {
                Button(
                    onClick = { onGrantPermissionClick(permission) },
                    colors = primaryActionButtonColors
                ) {
                    Text("Grant")
                }
            }
        }
    )
}

@Composable
private fun SectionCard(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun EnumChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle)
            }
        },
        leadingContent = {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
        }
    )
}

@Composable
private fun ThemeChips(
    selected: AppThemeMode,
    onSelected: (AppThemeMode) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == AppThemeMode.SYSTEM,
            onClick = { onSelected(AppThemeMode.SYSTEM) },
            label = { Text("System") }
        )
        FilterChip(
            selected = selected == AppThemeMode.LIGHT,
            onClick = { onSelected(AppThemeMode.LIGHT) },
            label = { Text("Light") }
        )
        FilterChip(
            selected = selected == AppThemeMode.DARK,
            onClick = { onSelected(AppThemeMode.DARK) },
            label = { Text("Dark") }
        )
    }
}

private fun permissionLabel(granted: Boolean): String {
    return if (granted) "Granted" else "Not granted"
}

private const val PRIVACY_POLICY_URL = "https://calltracker-privacy.web.app"