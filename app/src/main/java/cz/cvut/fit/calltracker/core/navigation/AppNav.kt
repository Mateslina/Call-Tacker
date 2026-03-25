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
import cz.cvut.fit.calltracker.core.di.TimeTrackingEntryPoint
import cz.cvut.fit.calltracker.core.di.TimesmithEntryPoint
import cz.cvut.fit.calltracker.core.onboarding.OnboardingAction
import cz.cvut.fit.calltracker.core.onboarding.OnboardingScreen
import cz.cvut.fit.calltracker.core.onboarding.OnboardingViewModel
import cz.cvut.fit.calltracker.core.permissions.ui.rememberPermissionRequestHandler
import cz.cvut.fit.calltracker.features.contacts.ui.ContactDetailRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsRoute
import cz.cvut.fit.calltracker.features.contacts.ui.ContactsSearchRoute
import cz.cvut.fit.calltracker.features.contacts.ui.openInsertContact
import cz.cvut.fit.calltracker.features.dialpad.ui.DialPadRoute
import cz.cvut.fit.calltracker.features.recents.ui.RecentsRoute
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthRoute
import cz.cvut.fit.calltracker.features.timetracking.entries.ui.TimeEntriesRoute
import cz.cvut.fit.calltracker.features.timetracking.entries.ui.TimeEntryEditRoute
import cz.cvut.fit.calltracker.features.timetracking.export.ui.TimesmithCallExportRoute
import cz.cvut.fit.calltracker.features.timetracking.settings.ui.TimeTrackingSettingsRoute
import dagger.hilt.android.EntryPointAccessors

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

    fun refreshPermissionDependentState() {
        accessViewModel.refresh()
        onboardingViewModel.refresh()
    }

    val requester = rememberAppPermissionRequester { _, _ ->
        refreshPermissionDependentState()
    }

    val runtimePermissionRequester = rememberPermissionRequestHandler { _, _ ->
        refreshPermissionDependentState()
    }

    val timesmithEntryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        TimesmithEntryPoint::class.java
    )
    val timeTrackingEntryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        TimeTrackingEntryPoint::class.java
    )

    val repo = timesmithEntryPoint.timesmithRepository()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessViewModel.refresh()
                onboardingViewModel.refresh()

                timeTrackingEntryPoint.callMonitorInitializer().init()
                timeTrackingEntryPoint.callTimeTrackingInitializer().init()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(onboardingState.showOnboarding) {
        if (!onboardingState.showOnboarding) {
            timeTrackingEntryPoint.callMonitorInitializer().init()
            timeTrackingEntryPoint.callTimeTrackingInitializer().init()
        }
    }

    if (onboardingState.showOnboarding) {
        OnboardingScreen(
            state = onboardingState,
            onAction = { action ->
                when (action) {
                    is OnboardingAction.RequestPermission -> {
                        requester.request(action.permission) {
                            refreshPermissionDependentState()
                            timeTrackingEntryPoint.callMonitorInitializer().init()
                            timeTrackingEntryPoint.callTimeTrackingInitializer().init()
                        }
                    }

                    is OnboardingAction.RequestRuntimePermission -> {
                        runtimePermissionRequester.request(action.permission)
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
            currentRoute != Route.ContactDetail.route &&
            currentRoute != Route.TimeEntryEdit.route &&
            currentRoute != Route.TimesmithCallExport.route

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
                                if (item.route == Route.TimeEntries && !repo.isLoggedIn()) {
                                    navController.navigate(Route.TimesmithAuth.route)
                                } else {
                                    navController.navigate(item.route.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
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
                    },
                    onOpenTimesmithExport = { entry ->
                        navController.navigate(
                            Route.TimesmithCallExport.create(
                                callLogId = entry.id,
                                number = entry.number,
                                displayName = entry.displayName,
                                dateMillis = entry.dateMillis,
                                durationSeconds = entry.durationSeconds
                            )
                        )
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

            composable(Route.TimeEntries.route) {
                TimeEntriesRoute(
                    contentPadding = innerPadding,
                    onOpenSettings = {
                        navController.navigate(Route.TimeTrackingSettings.route)
                    },
                    onOpenEntry = { entryId ->
                        navController.navigate(Route.TimeEntryEdit.create(entryId))
                    }
                )
            }

            composable(
                route = Route.TimeEntryEdit.route,
                arguments = listOf(
                    navArgument(Route.TimeEntryEdit.ARG_ENTRY_ID) {
                        type = NavType.StringType
                    }
                )
            ) { entry ->
                val entryId =
                    entry.arguments?.getString(Route.TimeEntryEdit.ARG_ENTRY_ID).orEmpty()

                TimeEntryEditRoute(
                    entryId = entryId,
                    onBackClick = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Route.TimeTrackingSettings.route) {
                TimeTrackingSettingsRoute(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Route.TimesmithAuth.route) {
                TimesmithAuthRoute(
                    onBackClick = { navController.popBackStack() },
                    onLoggedIn = {
                        navController.navigate(Route.TimeEntries.route) {
                            popUpTo(Route.TimesmithAuth.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Route.TimesmithCallExport.route,
                arguments = listOf(
                    navArgument(Route.TimesmithCallExport.ARG_CALL_LOG_ID) {
                        type = NavType.StringType
                    },
                    navArgument(Route.TimesmithCallExport.ARG_NUMBER) {
                        type = NavType.StringType
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DISPLAY_NAME) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DATE_MILLIS) {
                        type = NavType.LongType
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DURATION_SECONDS) {
                        type = NavType.LongType
                    }
                )
            ) {
                TimesmithCallExportRoute(
                    onBackClick = { navController.popBackStack() },
                    onRequireLogin = {
                        navController.navigate(Route.TimesmithAuth.route)
                    },
                    onSaved = { navController.popBackStack() }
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