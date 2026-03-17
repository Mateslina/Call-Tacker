package cz.cvut.fit.calltracker.features.contacts.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessViewModel
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.core.permissions.ui.PermissionGate
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactDetailUiEffect
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactDetailUiEvent
import cz.cvut.fit.calltracker.features.contacts.presentation.ContactDetailViewModel

@Composable
fun ContactDetailRoute(
    contentPadding: PaddingValues,
    lookupKey: String,
    onBack: () -> Unit,
    viewModel: ContactDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadContacts -> {
                viewModel.onEvent(ContactDetailUiEvent.ContactsPermissionResult(granted))
            }

            AppPermission.CallPhone -> {
                viewModel.onEvent(ContactDetailUiEvent.CallPermissionResult(granted))
            }

            AppPermission.WriteContacts -> {
                viewModel.onEvent(ContactDetailUiEvent.WriteContactsPermissionResult(granted))
            }

            AppPermission.ReadCallLog,
            AppPermission.WriteCallLog,
            AppPermission.PostNotifications,
            AppPermission.DefaultDialerRole -> Unit
        }

        accessViewModel.refresh()
    }

    val editContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onEvent(ContactDetailUiEvent.RefreshRequested)
    }

    LaunchedEffect(lookupKey) {
        viewModel.onEvent(ContactDetailUiEvent.ScreenOpened(lookupKey))
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ContactDetailUiEffect.RequestPermission -> {
                    requester.request(effect.permission)
                }

                ContactDetailUiEffect.NavigateBackAfterDelete -> {
                    onBack()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !state.hasReadContactsPermission -> {
                PermissionGate(
                    title = "Contacts access required",
                    description = "Allow access to load contact details.",
                    onRequest = {
                        requester.request(AppPermission.ReadContacts)
                    },
                    onOpenSettings = {
                        openAppSettings(context)
                    }
                )
            }

            state.showDeletePermissionGate -> {
                PermissionGate(
                    title = "Contacts edit access required",
                    description = "Allow contacts edit access to delete this contact directly from the app.",
                    onRequest = {
                        requester.request(AppPermission.WriteContacts)
                    },
                    onOpenSettings = {
                        openAppSettings(context)
                    }
                )
            }

            else -> {
                ContactDetailScreen(
                    contentPadding = contentPadding,
                    state = state,
                    onBack = onBack,
                    onCallClick = { viewModel.onEvent(ContactDetailUiEvent.CallClicked) },
                    onEditClick = {
                        state.contact?.let { contact ->
                            buildEditContactIntent(context, contact)?.let(editContactLauncher::launch)
                        }
                    },
                    onDeleteClick = {
                        viewModel.onEvent(ContactDetailUiEvent.DeleteClicked)
                    },
                    onMessageShown = { viewModel.onEvent(ContactDetailUiEvent.MessageShown) }
                )
            }
        }
    }

    if (state.showSimPicker) {
        SimPickerBottomSheet(
            options = state.simOptions,
            onDismiss = {
                viewModel.onEvent(ContactDetailUiEvent.SimPickerDismissed)
            },
            onSelect = { account ->
                viewModel.onEvent(ContactDetailUiEvent.SimSelected(account))
            }
        )
    }
}

private fun buildEditContactIntent(
    context: Context,
    contact: ContactItem
): Intent? {
    val id = contact.id.toLongOrNull() ?: return null

    val lookupUri = ContactsContract.Contacts.getLookupUri(
        id,
        contact.lookupKey
    ) ?: Uri.withAppendedPath(
        ContactsContract.Contacts.CONTENT_LOOKUP_URI,
        Uri.encode(contact.lookupKey)
    )

    val resolvedUri = ContactsContract.Contacts.lookupContact(
        context.contentResolver,
        lookupUri
    ) ?: lookupUri

    return Intent(Intent.ACTION_EDIT).apply {
        setDataAndType(resolvedUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
        putExtra("finishActivityOnSaveCompleted", true)
    }
}