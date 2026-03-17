package cz.cvut.fit.calltracker.features.contacts.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cz.cvut.fit.calltracker.core.access.AppAccessViewModel
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.core.permissions.ui.PermissionGate
import cz.cvut.fit.calltracker.features.contacts.presentation.SearchContactsUiEffect
import cz.cvut.fit.calltracker.features.contacts.presentation.SearchContactsUiEvent
import cz.cvut.fit.calltracker.features.contacts.presentation.SearchContactsViewModel

@Composable
fun ContactsSearchRoute(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: SearchContactsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadContacts -> {
                viewModel.onEvent(SearchContactsUiEvent.PermissionResult(granted))
            }

            AppPermission.WriteContacts,
            AppPermission.ReadCallLog,
            AppPermission.WriteCallLog,
            AppPermission.CallPhone,
            AppPermission.PostNotifications,
            AppPermission.DefaultDialerRole -> Unit
        }

        accessViewModel.refresh()
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(SearchContactsUiEvent.ScreenOpened)
    }

    DisposableEffect(lifecycleOwner) {
        var skipFirstResume = true

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipFirstResume) {
                    skipFirstResume = false
                } else {
                    viewModel.onEvent(SearchContactsUiEvent.RefreshRequested)
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchContactsUiEffect.RequestPermission -> {
                    requester.request(effect.permission)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!state.hasReadContactsPermission) {
            PermissionGate(
                title = "Contacts access required",
                description = "Allow access to search saved contacts.",
                onRequest = {
                    requester.request(AppPermission.ReadContacts)
                },
                onOpenSettings = {
                    openAppSettings(context)
                }
            )
        } else {
            ContactsSearchScreen(
                contentPadding = contentPadding,
                state = state,
                onBack = onBack,
                onQueryChanged = { viewModel.onEvent(SearchContactsUiEvent.QueryChanged(it)) },
                onContactClick = onOpenDetail,
                onAddContactClick = { openInsertContact(context) },
                onMessageShown = { viewModel.onEvent(SearchContactsUiEvent.MessageShown) }
            )
        }
    }
}