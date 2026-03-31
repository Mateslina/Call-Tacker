package cz.cvut.fit.calltracker.core.onboarding

import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.access.AppPermission

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit
) {
    val requiredItems = buildRequiredItems(state)
    val optionalItems = buildOptionalItems(state)

    Surface(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Set up access",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Allow the permissions needed for recents, Timesmith export and automatic call tracking, then review battery settings so tracking stays alive all day.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

                        HorizontalDivider()

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = {}, enabled = false, label = { Text("Done ${state.grantedCount}/${state.totalCount}") })
                            AssistChip(onClick = {}, enabled = false, label = { Text("Required ${state.requiredGrantedCount}/2") })
                            AssistChip(onClick = {}, enabled = false, label = { Text("Optional ${state.optionalGrantedCount}/2") })
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Required permissions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(requiredItems) { item ->
                PermissionCard(item = item, onAction = onAction)
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Without these two permissions automatic call tracking cannot work correctly.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Call log is needed for recents and export. Phone state is needed to detect call start and end.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Recommended permissions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(optionalItems) { item ->
                PermissionCard(item = item, onAction = onAction)
            }

            if (state.isBatteryOptimizationSupported) {
                item {
                    Text(
                        text = "Battery optimization",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(
                                    imageVector = Icons.Default.BatterySaver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (state.isIgnoringBatteryOptimizations) {
                                            "Battery optimization already disabled"
                                        } else {
                                            "Disable battery optimization for reliable background tracking"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        text = "On ${state.manufacturerName} and newer Android versions, battery restrictions may stop call tracking in the background. Set this app to Unrestricted or No restrictions if your phone offers that option.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onAction(OnboardingAction.OpenBatteryOptimizationSettings) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open battery settings")
                                }

                                OutlinedButton(
                                    onClick = { onAction(OnboardingAction.OpenAppBatterySettings) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open app info")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { onAction(OnboardingAction.Continue) },
                    enabled = state.canContinue,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state.canContinue) {
                            "Continue to the app"
                        } else {
                            "Finish required permissions"
                        }
                    )
                }
            }
        }
    }
}

private data class PermissionItem(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val granted: Boolean,
    val action: OnboardingAction?
)

@Composable
private fun PermissionCard(
    item: PermissionItem,
    onAction: (OnboardingAction) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = if (item.granted) Icons.Default.CheckCircle else item.icon,
                    contentDescription = null,
                    tint = if (item.granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.action != null) {
                OutlinedButton(
                    onClick = { onAction(item.action) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !item.granted
                ) {
                    Text(if (item.granted) "Allowed" else "Allow")
                }
            }
        }
    }
}

private fun buildRequiredItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Phone state",
            description = "Needed to detect call start and end for automatic tracking.",
            icon = Icons.Default.PhoneAndroid,
            granted = state.access.hasReadPhoneState,
            action = OnboardingAction.RequestRuntimePermission(Manifest.permission.READ_PHONE_STATE)
        ),
        PermissionItem(
            title = "Call log",
            description = "Needed for Recents, export and resolving the final call details.",
            icon = Icons.Default.History,
            granted = state.access.hasReadCallLog,
            action = OnboardingAction.RequestPermission(AppPermission.ReadCallLog)
        )
    )
}

private fun buildOptionalItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Contacts",
            description = "Improves contact names and future project or tag mapping.",
            icon = Icons.Default.Contacts,
            granted = state.access.hasReadContacts,
            action = OnboardingAction.RequestPermission(AppPermission.ReadContacts)
        ),
        PermissionItem(
            title = "Notifications",
            description = "Recommended for the persistent background tracking notification on newer Android versions.",
            icon = Icons.Default.Notifications,
            granted = state.access.hasPostNotifications,
            action = OnboardingAction.RequestPermission(AppPermission.PostNotifications)
        )
    )
}
