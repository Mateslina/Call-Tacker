package cz.cvut.fit.calltracker.features.contacts.ui

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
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
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactsUiEffect
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactsUiEvent
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactsViewModel

@Composable
fun ContactsRoute(
    contentPadding: PaddingValues,
    onOpenSearch: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: ContactsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadContacts -> {
                viewModel.onEvent(ContactsUiEvent.PermissionResult(granted))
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
        viewModel.onEvent(ContactsUiEvent.ScreenOpened)
    }

    DisposableEffect(lifecycleOwner) {
        var skipInitialResume = true

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipInitialResume) {
                    skipInitialResume = false
                } else {
                    viewModel.onEvent(ContactsUiEvent.RefreshRequested)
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
                is ContactsUiEffect.RequestPermission -> {
                    requester.request(effect.permission)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!state.hasReadContactsPermission) {
            PermissionGate(
                title = "Contacts access required",
                description = "Allow access to show and search contacts.",
                onRequest = {
                    requester.request(AppPermission.ReadContacts)
                },
                onOpenSettings = {
                    openAppSettings(context)
                }
            )
        } else {
            ContactsScreen(
                contentPadding = contentPadding,
                state = state,
                onSearchClick = onOpenSearch,
                onContactClick = onOpenDetail,
                onFavoriteClick = { lookupKey ->
                    viewModel.onEvent(ContactsUiEvent.FavoriteClicked(lookupKey))
                },
                onMessageShown = {
                    viewModel.onEvent(ContactsUiEvent.MessageShown)
                }
            )
        }
    }
}

fun openInsertContact(context: Context) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
    }
    context.startActivity(intent)
}