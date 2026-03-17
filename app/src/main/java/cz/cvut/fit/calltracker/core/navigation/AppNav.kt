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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cz.cvut.fit.calltracker.core.access.AppAccessViewModel
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.onboarding.OnboardingAction
import cz.cvut.fit.calltracker.core.onboarding.OnboardingScreen
import cz.cvut.fit.calltracker.core.onboarding.OnboardingViewModel
import cz.cvut.fit.calltracker.features.contacts.ui.ContactDetailRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsSearchRoute
import cz.cvut.fit.calltracker.features.contacts.ui.openInsertContact
import cz.cvut.fit.calltracker.features.dialpad.ui.DialPadRoute
import cz.cvut.fit.calltracker.features.recents.ui.RecentsRoute

@Composable
fun AppNav(
    initialDialNumber: String = "",
    shouldAutoPlaceInitialCall: Boolean = false,
    onInitialDialRequestConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val accessViewModel: AppAccessViewModel = hiltViewModel()
    val onboardingViewModel: OnboardingViewModel = hiltViewModel()

    val onboardingState by onboardingViewModel.state.collectAsStateWithLifecycle()

    val requester = rememberAppPermissionRequester { _, _ ->
        accessViewModel.refresh()
        onboardingViewModel.refresh()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessViewModel.refresh()
                onboardingViewModel.refresh()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (onboardingState.showOnboarding) {
        OnboardingScreen(
            state = onboardingState,
            onAction = { action ->
                when (action) {
                    is OnboardingAction.RequestPermission -> {
                        requester.request(action.permission) {
                            accessViewModel.refresh()
                            onboardingViewModel.refresh()
                        }
                    }

                    OnboardingAction.Continue -> {
                        onboardingViewModel.completeOnboarding()
                    }
                }
            }
        )
        return
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val showBottomBar = currentRoute != Route.ContactsSearch.route &&
            currentRoute != Route.ContactDetail.route

    val showAddContactFab = currentRoute == Route.Contacts.route ||
            currentRoute == Route.ContactsSearch.route

    LaunchedEffect(initialDialNumber, shouldAutoPlaceInitialCall) {
        if (initialDialNumber.isBlank()) return@LaunchedEffect

        if (currentRoute != Route.Dialpad.route) {
            navController.navigate(Route.Dialpad.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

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
                DialPadRoute(
                    contentPadding = innerPadding,
                    initialNumber = initialDialNumber,
                    shouldAutoPlaceCall = shouldAutoPlaceInitialCall,
                    onExternalNumberHandled = onInitialDialRequestConsumed
                )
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