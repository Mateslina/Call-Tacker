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
                        text = "Nastavení přístupu",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Nejdřív povol přístup, který aplikace potřebuje pro zobrazení hovorů, export do Timesmith a sledování telefonních aktivit.",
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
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

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text("Hotovo ${state.grantedCount}/${state.totalCount}")
                                }
                            )

                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text("Povinné ${state.requiredGrantedCount}/2")
                                }
                            )

                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = {
                                    Text("Doporučené ${state.optionalGrantedCount}/2")
                                }
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Povinná oprávnění",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(requiredItems) { item ->
                PermissionCard(
                    item = item,
                    onAction = onAction
                )
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Bez těchto dvou oprávnění nebude aplikace fungovat správně.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Historie hovorů je nutná pro Recents a export. Stav telefonu je nutný pro detekci hovoru a návazné časové akce.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Doporučená oprávnění",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(optionalItems) { item ->
                PermissionCard(
                    item = item,
                    onAction = onAction
                )
            }

            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tato oprávnění můžeš povolit i později.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Kontakty zlepší zobrazení jmen a mapování. Oznámení pomohou zobrazovat důležité informace o průběhu sledování.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                            "Pokračovat do aplikace"
                        } else {
                            "Dokonči povinná oprávnění"
                        }
                    )
                }
            }

            if (!state.canContinue) {
                item {
                    Text(
                        text = "Pokračování se odemkne po povolení stavu telefonu a historie hovorů.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (!state.access.hasReadContacts || !state.access.hasPostNotifications) {
                item {
                    OutlinedButton(
                        onClick = { onAction(OnboardingAction.Continue) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pokračovat bez doporučených oprávnění")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    item: PermissionItem,
    onAction: (OnboardingAction) -> Unit
) {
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

            if (item.granted) {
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
            } else if (item.action != null) {
                Button(
                    onClick = { onAction(item.action) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(item.buttonLabel)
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
    val grantedLabel: String,
    val buttonLabel: String,
    val action: OnboardingAction?
)

private fun buildRequiredItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Stav telefonu",
            description = "Nutné pro rozpoznání začátku a konce hovoru a pro návazné časové akce v aplikaci.",
            icon = Icons.Default.PhoneAndroid,
            granted = state.access.hasReadPhoneState,
            grantedLabel = "Přístup ke stavu telefonu je povolen",
            buttonLabel = "Povolit stav telefonu",
            action = OnboardingAction.RequestRuntimePermission(
                Manifest.permission.READ_PHONE_STATE
            )
        ),
        PermissionItem(
            title = "Historie hovorů",
            description = "Nutné pro obrazovku Recents a pro správné předvyplnění exportu jednotlivých hovorů.",
            icon = Icons.Default.History,
            granted = state.access.hasReadCallLog,
            grantedLabel = "Přístup k historii hovorů je povolen",
            buttonLabel = "Povolit historii hovorů",
            action = OnboardingAction.RequestPermission(AppPermission.ReadCallLog)
        )
    )
}

private fun buildOptionalItems(state: OnboardingUiState): List<PermissionItem> {
    return listOf(
        PermissionItem(
            title = "Kontakty",
            description = "Doporučeno pro zobrazení jmen místo čísel a pro lepší opakované mapování projektů a tagů.",
            icon = Icons.Default.Contacts,
            granted = state.access.hasReadContacts,
            grantedLabel = "Přístup ke kontaktům je povolen",
            buttonLabel = "Povolit kontakty",
            action = OnboardingAction.RequestPermission(AppPermission.ReadContacts)
        ),
        PermissionItem(
            title = "Oznámení",
            description = "Doporučeno, pokud chceš mít důležité informace o sledování a stavech aplikace viditelné i mimo obrazovku aplikace.",
            icon = Icons.Default.Notifications,
            granted = state.access.hasPostNotifications,
            grantedLabel = "Přístup k oznámením je povolen",
            buttonLabel = "Povolit oznámení",
            action = OnboardingAction.RequestPermission(AppPermission.PostNotifications)
        )
    )
}