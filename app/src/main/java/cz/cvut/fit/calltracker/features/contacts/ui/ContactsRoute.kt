package cz.cvut.fit.calltracker.features.contacts.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(ContactsUiEvent.PermissionResult(granted))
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
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        viewModel.onEvent(ContactsUiEvent.PermissionResult(true))
                    } else {
                        permissionLauncher.launch(effect.permission)
                    }
                }
            }
        }
    }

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

fun openInsertContact(context: Context) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
    }
    context.startActivity(intent)
}