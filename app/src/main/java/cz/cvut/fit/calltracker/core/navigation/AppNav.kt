package cz.cvut.fit.calltracker.core.navigation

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
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.battery.openAppBatterySettings
import cz.cvut.fit.calltracker.core.battery.openBatteryOptimizationSettings
import cz.cvut.fit.calltracker.core.di.TimeTrackingEntryPoint
import cz.cvut.fit.calltracker.core.di.TimesmithEntryPoint
import cz.cvut.fit.calltracker.core.onboarding.OnboardingAction
import cz.cvut.fit.calltracker.core.onboarding.OnboardingScreen
import cz.cvut.fit.calltracker.core.onboarding.OnboardingViewModel
import cz.cvut.fit.calltracker.core.permissions.ui.rememberPermissionRequestHandler
import cz.cvut.fit.calltracker.features.recents.ui.RecentsRoute
import cz.cvut.fit.calltracker.features.settings.ui.TimeTrackingSettingsRoute
import cz.cvut.fit.calltracker.features.timetracking.auth.ui.TimesmithAuthRoute
import cz.cvut.fit.calltracker.features.timetracking.detail.ui.TimeEntryEditRoute
import cz.cvut.fit.calltracker.features.timetracking.export.ui.TimesmithCallExportRoute
import cz.cvut.fit.calltracker.features.timetracking.list.ui.TimeEntriesRoute
import dagger.hilt.android.EntryPointAccessors

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val onboardingViewModel: OnboardingViewModel = hiltViewModel()
    val onboardingState by onboardingViewModel.state.collectAsStateWithLifecycle()

    val timesmithEntryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        TimesmithEntryPoint::class.java
    )
    val timeTrackingEntryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        TimeTrackingEntryPoint::class.java
    )

    val repo = timesmithEntryPoint.timesmithRepository()
    val callTrackingServiceController = timeTrackingEntryPoint.callTrackingServiceController()

    fun refreshPermissionDependentState() {
        onboardingViewModel.refresh()
    }

    fun refreshTrackingState() {
        callTrackingServiceController.refreshTrackingState()
    }

    val requester = rememberAppPermissionRequester { _, _ ->
        refreshPermissionDependentState()
        refreshTrackingState()
    }

    val runtimePermissionRequester = rememberPermissionRequestHandler { _, _ ->
        refreshPermissionDependentState()
        refreshTrackingState()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onboardingViewModel.refresh()
                refreshTrackingState()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(onboardingState.showOnboarding) {
        if (!onboardingState.showOnboarding) {
            refreshTrackingState()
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
                            refreshTrackingState()
                        }
                    }

                    is OnboardingAction.RequestRuntimePermission -> {
                        runtimePermissionRequester.request(action.permission)
                    }

                    OnboardingAction.OpenAppBatterySettings -> {
                        openAppBatterySettings(context)
                    }

                    OnboardingAction.OpenBatteryOptimizationSettings -> {
                        openBatteryOptimizationSettings(context)
                    }

                    OnboardingAction.Continue -> {
                        onboardingViewModel.completeOnboarding()
                        refreshTrackingState()
                    }
                }
            }
        )
        return
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val showBottomBar = currentRoute != Route.TimeEntryEdit.route &&
            currentRoute != Route.TimesmithCallExport.route &&
            currentRoute != Route.TimesmithAuth.route &&
            currentRoute != Route.TimeTrackingSettings.route

    fun navigateToTopLevel(route: Route) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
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
                            onClick = { navigateToTopLevel(item.route) },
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
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.Recents.route
        ) {
            composable(Route.Recents.route) {
                RecentsRoute(
                    contentPadding = innerPadding,
                    onOpenContactDetail = { },
                    onOpenTimesmithExport = { entries ->
                        navController.navigate(Route.TimesmithCallExport.create(entries))
                    },
                    onOpenTimeEntryDetail = { entryId ->
                        navController.navigate(Route.TimeEntryEdit.create(entryId))
                    },
                    onOpenTimeEntryGroupDetail = { primaryEntryId, entryIds, groupTitle, groupDurationSeconds ->
                        navController.navigate(
                            Route.TimeEntryEdit.createGroup(
                                primaryEntryId = primaryEntryId,
                                entryIds = entryIds,
                                groupTitle = groupTitle,
                                groupStartTime = "",
                                groupEndTime = "",
                                groupDurationSeconds = groupDurationSeconds
                            )
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(Route.TimeTrackingSettings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Route.TimeEntries.route) {
                if (repo.isLoggedIn()) {
                    TimeEntriesRoute(
                        contentPadding = innerPadding,
                        onOpenSettings = {
                            navController.navigate(Route.TimeTrackingSettings.route)
                        },
                        onOpenEntry = { entryId ->
                            navController.navigate(Route.TimeEntryEdit.create(entryId))
                        },
                        onOpenGroupEdit = { primaryEntryId, entryIds, groupTitle, groupStartTime, groupEndTime, groupDurationSeconds ->
                            navController.navigate(
                                Route.TimeEntryEdit.createGroup(
                                    primaryEntryId = primaryEntryId,
                                    entryIds = entryIds,
                                    groupTitle = groupTitle,
                                    groupStartTime = groupStartTime,
                                    groupEndTime = groupEndTime,
                                    groupDurationSeconds = groupDurationSeconds
                                )
                            )
                        }
                    )
                } else {
                    TimesmithAuthRoute(
                        contentPadding = innerPadding,
                        showTopBar = false,
                        onBackClick = null,
                        onLoggedIn = {
                            navController.navigate(Route.TimeEntries.route) {
                                popUpTo(Route.TimeEntries.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            composable(
                route = Route.TimeEntryEdit.route,
                arguments = listOf(
                    navArgument(Route.TimeEntryEdit.ARG_ENTRY_ID) {
                        type = NavType.StringType
                    },
                    navArgument(Route.TimeEntryEdit.ARG_MODE) {
                        type = NavType.StringType
                        defaultValue = Route.TimeEntryEdit.MODE_SINGLE
                    },
                    navArgument(Route.TimeEntryEdit.ARG_ENTRY_IDS) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimeEntryEdit.ARG_GROUP_TITLE) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimeEntryEdit.ARG_GROUP_START_TIME) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimeEntryEdit.ARG_GROUP_END_TIME) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimeEntryEdit.ARG_GROUP_DURATION_SECONDS) {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) {
                TimeEntryEditRoute(
                    onBackClick = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Route.TimeTrackingSettings.route) {
                TimeTrackingSettingsRoute(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = Route.TimesmithAuth.route,
                arguments = listOf(
                    navArgument(Route.TimesmithAuth.ARG_REDIRECT) {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { backStackEntry ->
                val redirect = backStackEntry.arguments
                    ?.getString(Route.TimesmithAuth.ARG_REDIRECT)
                    .orEmpty()

                TimesmithAuthRoute(
                    contentPadding = innerPadding,
                    showTopBar = true,
                    onBackClick = { navController.popBackStack() },
                    onLoggedIn = {
                        if (redirect.isNotBlank()) {
                            navController.navigate(redirect) {
                                popUpTo(Route.TimesmithAuth.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable(
                route = Route.TimesmithCallExport.route,
                arguments = listOf(
                    navArgument(Route.TimesmithCallExport.ARG_CALLS_PAYLOAD) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimesmithCallExport.ARG_CALL_LOG_ID) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimesmithCallExport.ARG_NUMBER) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DISPLAY_NAME) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DATE_MILLIS) {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument(Route.TimesmithCallExport.ARG_DURATION_SECONDS) {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) {
                TimesmithCallExportRoute(
                    onBackClick = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
}