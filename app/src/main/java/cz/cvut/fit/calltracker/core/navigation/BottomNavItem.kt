package cz.cvut.fit.calltracker.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

data class BottomNavItem(
    val route: Route,
    val label: String,
    val icon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(Route.Dialpad, "Dialpad", Icons.Filled.Dialpad),
    BottomNavItem(Route.Recents, "Recents", Icons.Filled.History),
    BottomNavItem(Route.Contacts, "Contacts", Icons.Filled.Person),
    BottomNavItem(Route.TimeTrackingSettings, "Settings", Icons.Filled.Settings),
)