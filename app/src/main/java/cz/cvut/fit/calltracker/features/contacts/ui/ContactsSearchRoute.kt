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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(SearchContactsUiEvent.PermissionResult(granted))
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
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        viewModel.onEvent(SearchContactsUiEvent.PermissionResult(true))
                    } else {
                        permissionLauncher.launch(effect.permission)
                    }
                }
            }
        }
    }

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