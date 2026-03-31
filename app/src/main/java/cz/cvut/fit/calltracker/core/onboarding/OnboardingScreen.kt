package cz.cvut.fit.calltracker.core.onboarding

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.access.AppPermission

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit
) {
    val requiredItems = buildRequiredItems(state)
    val optionalItems = buildOptionalItems(state)
    val darkTheme = isSystemInDarkTheme()

    val primaryButtonColors = ButtonDefaults.buttonColors(
        containerColor = if (darkTheme) Color.White else Color.Black,
        contentColor = if (darkTheme) Color.Black else Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val secondaryButtonColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OnboardingHeroCard(
                    state = state
                )
            }

            item {
                SectionHeader(
                    title = "Required",
                    subtitle = "Needed for call history and automatic call tracking."
                )
            }

            items(requiredItems) { item ->
                PermissionCard(
                    item = item,
                    onAction = onAction,
                    primaryButtonColors = primaryButtonColors
                )
            }

            if (state.isBatteryOptimizationSupported) {
                item {
                    SectionHeader(
                        title = "Background reliability",
                        subtitle = "Recommended so tracking keeps working throughout the day."
                    )
                }

                item {
                    BatteryOptimizationCard(
                        state = state,
                        onAction = onAction,
                        primaryButtonColors = primaryButtonColors,
                        secondaryButtonColors = secondaryButtonColors
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Optional",
                    subtitle = "Useful improvements, but not required to continue."
                )
            }

            items(optionalItems) { item ->
                PermissionCard(
                    item = item,
                    onAction = onAction,
                    primaryButtonColors = primaryButtonColors
                )
            }

            item {
                ContinueCard(
                    canContinue = state.canContinue,
                    onContinue = { onAction(OnboardingAction.Continue) },
                    primaryButtonColors = primaryButtonColors
                )
            }
        }
    }
}

@Composable
private fun OnboardingHeroCard(
    state: OnboardingUiState
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = "Set up CallTracker",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Allow access to the required permissions, then review battery settings for more reliable background tracking.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgressChip(label = "Done ${state.grantedCount}/${state.totalCount}")
                ProgressChip(label = "Required ${state.requiredGrantedCount}/2")
                ProgressChip(label = "Optional ${state.optionalGrantedCount}/2")
            }

            HorizontalDivider()

            Text(
                text = state.readinessTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = state.readinessDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProgressChip(
    label: String
) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledLabelColor = MaterialTheme.colorScheme.onSurface,
            disabledLeadingIconContentColor = MaterialTheme.colorScheme.onSurface,
            disabledTrailingIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionCard(
    item: PermissionItem,
    onAction: (OnboardingAction) -> Unit,
    primaryButtonColors: ButtonColors
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (item.granted) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (item.granted) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.granted) {
                GrantedStatePill(
                    text = "Allowed"
                )
            } else if (item.action != null) {
                Button(
                    onClick = { onAction(item.action) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = primaryButtonColors
                ) {
                    Text(
                        text = item.buttonLabel,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryOptimizationCard(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit,
    primaryButtonColors: ButtonColors,
    secondaryButtonColors: ButtonColors
) {
    val description = if (state.isIgnoringBatteryOptimizations) {
        "Battery optimization is already disabled for this app."
    } else {
        "Turn off battery restrictions so automatic call tracking is less likely to stop in the background on your ${state.manufacturerName} device."
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.BatterySaver,
                            contentDescription = null,
                            tint = if (state.isIgnoringBatteryOptimizations) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Battery optimization",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.isIgnoringBatteryOptimizations) {
                GrantedStatePill(text = "Recommended setting applied")
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onAction(OnboardingAction.OpenBatteryOptimizationSettings) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = primaryButtonColors
                    ) {
                        Text("Open battery settings")
                    }

                    Button(
                        onClick = { onAction(OnboardingAction.OpenAppBatterySettings) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = secondaryButtonColors
                    ) {
                        Text("Open app battery page")
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueCard(
    canContinue: Boolean,
    onContinue: () -> Unit,
    primaryButtonColors: ButtonColors
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (canContinue) {
                    "Everything required is ready."
                } else {
                    "Allow phone state and call log to continue."
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = if (canContinue) {
                    "You can finish onboarding now. Optional access can still be enabled later in Settings."
                } else {
                    "The app needs these two permissions to detect calls and show recents correctly."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onContinue,
                enabled = canContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = primaryButtonColors
            ) {
                Text("Continue")
            }
        }
    }
}

@Composable
private fun GrantedStatePill(
    text: String
) {
    Row(
        modifier = Modifier
            .widthIn(min = 0.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(999.dp)
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )

        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private data class PermissionItem(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val granted: Boolean,
    val buttonLabel: String,
    val action: OnboardingAction?
)

private fun buildRequiredItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Phone state",
            description = "Detects when a call starts and ends.",
            icon = Icons.Default.PhoneAndroid,
            granted = state.access.hasReadPhoneState,
            buttonLabel = "Allow phone state",
            action = OnboardingAction.RequestRuntimePermission(
                Manifest.permission.READ_PHONE_STATE
            )
        ),
        PermissionItem(
            title = "Call log",
            description = "Loads recents and resolves final call details.",
            icon = Icons.Default.History,
            granted = state.access.hasReadCallLog,
            buttonLabel = "Allow call log",
            action = OnboardingAction.RequestPermission(AppPermission.ReadCallLog)
        )
    )
}

private fun buildOptionalItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Contacts",
            description = "Allows the app to map contact names to phone numbers.",
            icon = Icons.Default.Contacts,
            granted = state.access.hasReadContacts,
            buttonLabel = "Allow contacts",
            action = OnboardingAction.RequestPermission(AppPermission.ReadContacts)
        ),
        PermissionItem(
            title = "Notifications",
            description = "Helps keep background tracking visible on newer Android versions.",
            icon = Icons.Default.Notifications,
            granted = state.access.hasPostNotifications,
            buttonLabel = "Allow notifications",
            action = OnboardingAction.RequestPermission(AppPermission.PostNotifications)
        )
    )
}