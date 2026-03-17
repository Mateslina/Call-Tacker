package cz.cvut.fit.calltracker.core.onboarding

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
import androidx.compose.material.icons.filled.Call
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
                        text = "Finish the initial setup so the app can work as a proper dialer. You can continue even if not everything is enabled yet.",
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Recommended first step",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    text = "On many devices, setting the app as the default dialer opens the main system flow and may unlock or request the rest of the related phone access in one place. It is also required for recents and full telecom behavior.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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

                        if (!item.granted) {
                            Button(
                                onClick = {
                                    onAction(OnboardingAction.RequestPermission(item.permission))
                                },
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
    val permission: AppPermission
)

private fun buildItems(access: AppAccessState): List<OnboardingItem> {
    return buildList {
        add(
            OnboardingItem(
                title = "Set as default dialer",
                description = "Required for recents, telecom integration and the full dialer experience.",
                icon = Icons.Default.PhoneAndroid,
                granted = access.isDefaultDialer,
                grantedLabel = "Default dialer is active",
                buttonLabel = "Set as default",
                permission = AppPermission.DefaultDialerRole
            )
        )

        add(
            OnboardingItem(
                title = "Allow contacts",
                description = if (access.isDefaultDialer) {
                    "Needed for contact list, search and contact details."
                } else {
                    "Usually worth doing after the default dialer step, because that system flow may already cover the rest on supported devices."
                },
                icon = Icons.Default.Contacts,
                granted = access.hasReadContacts,
                grantedLabel = "Contacts access granted",
                buttonLabel = "Allow contacts",
                permission = AppPermission.ReadContacts
            )
        )

        add(
            OnboardingItem(
                title = "Allow call history",
                description = if (access.isDefaultDialer) {
                    "Needed for the recents tab and grouped call history."
                } else {
                    "Recents will not fully work until the app is also set as the default dialer."
                },
                icon = Icons.Default.History,
                granted = access.hasReadCallLog,
                grantedLabel = "Call history access granted",
                buttonLabel = "Allow call history",
                permission = AppPermission.ReadCallLog
            )
        )

        add(
            OnboardingItem(
                title = "Allow calling",
                description = "Needed to place calls directly from dialpad, contacts and recents.",
                icon = Icons.Default.Call,
                granted = access.hasCallPhone,
                grantedLabel = "Calling access granted",
                buttonLabel = "Allow calling",
                permission = AppPermission.CallPhone
            )
        )

        add(
            OnboardingItem(
                title = "Allow notifications",
                description = "Recommended for call state and call-related notifications.",
                icon = Icons.Default.Notifications,
                granted = access.hasPostNotifications,
                grantedLabel = "Notifications access granted",
                buttonLabel = "Allow notifications",
                permission = AppPermission.PostNotifications
            )
        )
    }
}