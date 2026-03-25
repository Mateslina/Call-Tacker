package cz.cvut.fit.calltracker.features.recents.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.ContactsContract
import android.widget.Toast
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
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.core.permissions.ui.PermissionGate
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEffect
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEvent
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsViewModel

@Composable
fun RecentsRoute(
    contentPadding: PaddingValues,
    onOpenContactDetail: (String) -> Unit,
    onOpenTimesmithExport: (List<CallLogEntry>) -> Unit,
    viewModel: RecentsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadCallLog -> {
                viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(granted))
            }

            AppPermission.ReadContacts -> {
                viewModel.onEvent(RecentsUiEvent.ReadContactsPermissionResult(granted))
            }

            AppPermission.CallPhone -> {
                viewModel.onEvent(RecentsUiEvent.CallPermissionResult(granted))
            }

            AppPermission.WriteCallLog -> {
                viewModel.onEvent(RecentsUiEvent.WriteCallLogPermissionResult(granted))
            }

            AppPermission.WriteContacts,
            AppPermission.PostNotifications,
            AppPermission.DefaultDialerRole -> Unit
        }

        accessViewModel.refresh()
    }

    DisposableEffect(lifecycleOwner) {
        var skipInitialResume = true

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipInitialResume) {
                    skipInitialResume = false
                } else {
                    viewModel.onEvent(RecentsUiEvent.ScreenOpened)
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(RecentsUiEvent.ScreenOpened)
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RecentsUiEffect.RequestPermission -> {
                    requester.request(effect.permission)
                }

                is RecentsUiEffect.OpenContactDetail -> {
                    onOpenContactDetail(effect.lookupKey)
                }

                is RecentsUiEffect.OpenTimesmithExport -> {
                    onOpenTimesmithExport(effect.entries)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !state.isDefaultDialer -> {
                PermissionGate(
                    title = "Default dialer required",
                    description = "Recents are available only when this app is set as the default dialer.",
                    onRequest = {
                        requester.request(AppPermission.DefaultDialerRole)
                    },
                    onOpenSettings = {
                        openAppSettings(context)
                    }
                )
            }

            !state.hasReadCallLogPermission -> {
                PermissionGate(
                    title = "Call history access required",
                    description = "Allow access to show recent calls.",
                    onRequest = {
                        requester.request(AppPermission.ReadCallLog)
                    },
                    onOpenSettings = {
                        openAppSettings(context)
                    }
                )
            }

            else -> {
                RecentsScreen(
                    contentPadding = contentPadding,
                    state = state,
                    onCallClick = { viewModel.onEvent(RecentsUiEvent.CallClicked(it)) },
                    onFilterSelected = { viewModel.onEvent(RecentsUiEvent.FilterSelected(it)) },
                    onOpenContactDetail = { entry ->
                        viewModel.onEvent(RecentsUiEvent.OpenContactDetailRequested(entry.number))
                    },
                    onCreateContact = { number ->
                        openCreateContact(context, number)
                    },
                    onAddToExistingContact = { number ->
                        openAddToExistingContact(context, number)
                    },
                    onCopyNumber = { number ->
                        copyNumber(context, number)
                    },
                    onSendSms = { number ->
                        openSms(context, number)
                    },
                    onBlockNumber = { number ->
                        blockNumber(context, number)
                    },
                    onExportToTimesmith = { entries ->
                        viewModel.onEvent(RecentsUiEvent.ExportToTimesmithRequested(entries))
                    },
                    onDeleteRecentGroup = { entries ->
                        viewModel.onEvent(
                            RecentsUiEvent.DeleteRecentGroupRequested(
                                callLogIds = entries.map { it.id }
                            )
                        )
                    },
                    onLoadMoreClick = {
                        viewModel.onEvent(RecentsUiEvent.LoadMoreClicked)
                    },
                    onMessageShown = { viewModel.onEvent(RecentsUiEvent.MessageShown) }
                )
            }
        }
    }

    if (state.showSimPicker) {
        SimPickerBottomSheet(
            options = state.simOptions,
            onDismiss = {
                viewModel.onEvent(RecentsUiEvent.SimPickerDismissed)
            },
            onSelect = { account ->
                viewModel.onEvent(RecentsUiEvent.SimSelected(account))
            }
        )
    }
}

private fun openCreateContact(context: Context, number: String) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.PHONE, number)
    }
    context.startActivity(intent)
}

private fun openAddToExistingContact(context: Context, number: String) {
    val intent = Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
        type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
        putExtra(ContactsContract.Intents.Insert.PHONE, number)
    }
    context.startActivity(intent)
}

private fun openSms(context: Context, number: String) {
    val intent = Intent(
        Intent.ACTION_SENDTO,
        Uri.parse("smsto:${Uri.encode(number)}")
    )
    context.startActivity(intent)
}

private fun copyNumber(context: Context, number: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("phone_number", number))
    Toast.makeText(context, "Number copied", Toast.LENGTH_SHORT).show()
}

private fun blockNumber(context: Context, number: String) {
    if (number.isBlank()) {
        Toast.makeText(context, "Phone number not available", Toast.LENGTH_SHORT).show()
        return
    }

    if (!BlockedNumberContract.canCurrentUserBlockNumbers(context)) {
        Toast.makeText(context, "Blocking numbers is not available", Toast.LENGTH_SHORT).show()
        return
    }

    runCatching {
        val values = ContentValues().apply {
            put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number)
        }

        context.contentResolver.insert(
            BlockedNumberContract.BlockedNumbers.CONTENT_URI,
            values
        )
    }.onSuccess {
        Toast.makeText(context, "Number blocked", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Failed to block number", Toast.LENGTH_SHORT).show()
    }
}