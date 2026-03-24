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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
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
import cz.cvut.fit.calltracker.core.access.AppAccessState
import cz.cvut.fit.calltracker.core.access.AppPermission

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit
) {
    val items = buildItems(state.access)

    Surface(
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Welcome",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Enable the permissions needed for automatic call time tracking. Default dialer is not required for this setup.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Time tracking status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = when {
                                state.access.canUseEnhancedCallTimeTrackingMapping ->
                                    "Everything needed for call tracking and contact-based mapping is enabled."
                                state.access.canUseBasicCallTimeTracking ->
                                    "Core call tracking is ready. Contacts access is still recommended for better matching and future mappings."
                                else ->
                                    "Enable call state and call history access first so the app can start and finish time entries for phone calls."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!state.access.isDefaultDialer) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Default dialer is optional",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text = "You do not need default dialer role for call time tracking. It is only needed later for full telecom behavior and recents tied to the system dialer role.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(items) { item ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.granted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    text = if (item.granted) item.grantedLabel else item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!item.granted && item.action != null) {
                            Button(
                                onClick = { onAction(item.action) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(item.buttonLabel)
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = item.grantedLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { onAction(OnboardingAction.Continue) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continue")
                }
            }
        }
    }
}

private data class OnboardingItem(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val granted: Boolean,
    val grantedLabel: String,
    val buttonLabel: String,
    val action: OnboardingAction?
)

private fun buildItems(access: AppAccessState): List<OnboardingItem> {
    return buildList {
        add(
            OnboardingItem(
                title = "Allow call state",
                description = "Required so the app can detect when a call starts and ends and create or stop the corresponding time entry.",
                icon = Icons.Default.PhoneAndroid,
                granted = access.hasReadPhoneState,
                grantedLabel = "Call state access granted",
                buttonLabel = "Allow call state",
                action = OnboardingAction.RequestRuntimePermission(
                    Manifest.permission.READ_PHONE_STATE
                )
            )
        )

        add(
            OnboardingItem(
                title = "Allow call history",
                description = "Required so the app can read the finished call and map the time entry to the correct phone number.",
                icon = Icons.Default.History,
                granted = access.hasReadCallLog,
                grantedLabel = "Call history access granted",
                buttonLabel = "Allow call history",
                action = OnboardingAction.RequestPermission(AppPermission.ReadCallLog)
            )
        )

        add(
            OnboardingItem(
                title = "Allow contacts",
                description = "Recommended for more stable matching by contact and for reusing project and tag mapping on future calls.",
                icon = Icons.Default.Contacts,
                granted = access.hasReadContacts,
                grantedLabel = "Contacts access granted",
                buttonLabel = "Allow contacts",
                action = OnboardingAction.RequestPermission(AppPermission.ReadContacts)
            )
        )

        add(
            OnboardingItem(
                title = "Allow notifications",
                description = "Recommended so call-related tracking feedback and foreground behavior remain visible on supported Android versions.",
                icon = Icons.Default.Notifications,
                granted = access.hasPostNotifications,
                grantedLabel = "Notifications access granted",
                buttonLabel = "Allow notifications",
                action = OnboardingAction.RequestPermission(AppPermission.PostNotifications)
            )
        )
    }
}