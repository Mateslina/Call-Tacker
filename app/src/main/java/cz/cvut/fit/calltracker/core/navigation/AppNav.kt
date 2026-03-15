package cz.cvut.fit.calltracker.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cz.cvut.fit.calltracker.features.contacts.ui.ContactDetailRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsSearchRoute
import cz.cvut.fit.calltracker.features.contacts.ui.openInsertContact
import cz.cvut.fit.calltracker.features.dialpad.ui.DialPadRoute
import cz.cvut.fit.calltracker.features.recents.ui.RecentsRoute

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val showBottomBar = currentRoute != Route.ContactsSearch.route &&
            currentRoute != Route.ContactDetail.route

    val showAddContactFab = currentRoute == Route.Contacts.route ||
            currentRoute == Route.ContactsSearch.route

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showAddContactFab) {
                FloatingActionButton(
                    onClick = { openInsertContact(context) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add contact"
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.Dialpad.route
        ) {
            composable(Route.Dialpad.route) {
                DialPadRoute(contentPadding = innerPadding)
            }

            composable(Route.Recents.route) {
                RecentsRoute(
                    contentPadding = innerPadding,
                    onOpenContactDetail = { lookupKey ->
                        navController.navigate(Route.ContactDetail.create(lookupKey))
                    }
                )
            }

            composable(Route.Contacts.route) {
                ContactsRoute(
                    contentPadding = innerPadding,
                    onOpenSearch = {
                        navController.navigate(Route.ContactsSearch.route)
                    },
                    onOpenDetail = { lookupKey ->
                        navController.navigate(Route.ContactDetail.create(lookupKey))
                    }
                )
            }

            composable(Route.ContactsSearch.route) {
                ContactsSearchRoute(
                    contentPadding = innerPadding,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { lookupKey ->
                        navController.navigate(Route.ContactDetail.create(lookupKey))
                    }
                )
            }

            composable(
                route = Route.ContactDetail.route,
                arguments = listOf(
                    navArgument(Route.ContactDetail.ARG_LOOKUP_KEY) {
                        type = NavType.StringType
                    }
                )
            ) { entry ->
                val lookupKey =
                    entry.arguments?.getString(Route.ContactDetail.ARG_LOOKUP_KEY).orEmpty()

                ContactDetailRoute(
                    contentPadding = innerPadding,
                    lookupKey = lookupKey,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}