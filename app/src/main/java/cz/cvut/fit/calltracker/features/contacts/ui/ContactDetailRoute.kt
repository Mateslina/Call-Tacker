package cz.cvut.fit.calltracker.features.contacts.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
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

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(ContactDetailUiEvent.ContactsPermissionResult(granted))
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(ContactDetailUiEvent.CallPermissionResult(granted))
    }

    val writeContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(ContactDetailUiEvent.WriteContactsPermissionResult(granted))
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
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        when (effect.permission) {
                            android.Manifest.permission.READ_CONTACTS ->
                                viewModel.onEvent(ContactDetailUiEvent.ContactsPermissionResult(true))

                            android.Manifest.permission.CALL_PHONE ->
                                viewModel.onEvent(ContactDetailUiEvent.CallPermissionResult(true))

                            android.Manifest.permission.WRITE_CONTACTS ->
                                viewModel.onEvent(ContactDetailUiEvent.WriteContactsPermissionResult(true))
                        }
                    } else {
                        when (effect.permission) {
                            android.Manifest.permission.READ_CONTACTS ->
                                contactsPermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)

                            android.Manifest.permission.CALL_PHONE ->
                                callPermissionLauncher.launch(android.Manifest.permission.CALL_PHONE)

                            android.Manifest.permission.WRITE_CONTACTS ->
                                writeContactsPermissionLauncher.launch(android.Manifest.permission.WRITE_CONTACTS)
                        }
                    }
                }

                ContactDetailUiEffect.NavigateBackAfterDelete -> {
                    onBack()
                }
            }
        }
    }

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